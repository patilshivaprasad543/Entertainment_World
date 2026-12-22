package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.NotificationService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Handles Indian Companies Act Section 42 private placement compliance, Super Admin KYC &
 * Pitch Profile moderation, watermarked Deal Room audit logging, Q&A + meeting scheduling,
 * strict bank-matched escrow transfers, 60-day PAS-3 share allotment tracking, and refunds.
 */
@Service
public class FundraisingComplianceService {

    public static final int DEFAULT_MAX_OFFEREES = 200;
    private static final int ALLOTMENT_STATUTORY_DAYS = 60;
    private static final Set<String> VALID_AUDIT_ACTIONS = Set.of(
            "VIEWED_DECK", "DOWNLOADED_FINANCIALS", "ACCEPTED_TERM_SHEET", "SUBMITTED_UTR"
    );
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Long>> LIST_LONG_TYPE = new TypeReference<>() {};

    private final CastingPitchProfileRepository pitchProfileRepo;
    private final InvestmentTransactionRepository txRepo;
    private final DealRoomAuditLogRepository auditLogRepo;
    private final DealQaMessageRepository qaMessageRepo;
    private final InvestmentRequestRepository requestRepo;
    private final InvestmentDealRepository dealRepo;
    private final InvestorProfileRepository investorProfileRepo;
    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;
    private final UserAccountRepository userAccountRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final NotificationService companyNotificationService;
    private final PortalBridgeService portalBridgeService;
    private final RazorpayPaymentTransactionRepository razorpayTxRepo;
    private final FundraisingRequestRepository fundraisingRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionHouseRepository phRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionProjectRepository prodProjectRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private NotificationRepository phNotifRepo;

    public FundraisingComplianceService(
            CastingPitchProfileRepository pitchProfileRepo,
            InvestmentTransactionRepository txRepo,
            DealRoomAuditLogRepository auditLogRepo,
            DealQaMessageRepository qaMessageRepo,
            InvestmentRequestRepository requestRepo,
            InvestmentDealRepository dealRepo,
            InvestorProfileRepository investorProfileRepo,
            CastingCompanyRepository companyRepo,
            CastingProjectRepository projectRepo,
            UserAccountRepository userAccountRepo,
            VendorNotificationRepository vendorNotificationRepo,
            NotificationService companyNotificationService,
            PortalBridgeService portalBridgeService,
            RazorpayPaymentTransactionRepository razorpayTxRepo,
            FundraisingRequestRepository fundraisingRepo
    ) {
        this.pitchProfileRepo = pitchProfileRepo;
        this.txRepo = txRepo;
        this.auditLogRepo = auditLogRepo;
        this.qaMessageRepo = qaMessageRepo;
        this.requestRepo = requestRepo;
        this.dealRepo = dealRepo;
        this.investorProfileRepo = investorProfileRepo;
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
        this.userAccountRepo = userAccountRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.companyNotificationService = companyNotificationService;
        this.portalBridgeService = portalBridgeService;
        this.razorpayTxRepo = razorpayTxRepo;
        this.fundraisingRepo = fundraisingRepo;
    }

    public static String currentFinancialYear() {
        LocalDate now = LocalDate.now();
        int startYear = now.getMonthValue() >= 4 ? now.getYear() : now.getYear() - 1;
        int endShort = (startYear + 1) % 100;
        return startYear + "-" + String.format("%02d", endShort);
    }

    // ==================== PITCH PROFILE & SECTION 42 200-OFFEREE GUARD ====================

    @Transactional
    public CastingPitchProfile getOrCreatePitchProfile(Long companyId, String fyRaw) {
        String fy = notBlank(fyRaw) ? fyRaw.trim() : currentFinancialYear();
        return pitchProfileRepo.findFirstByCastingCompanyIdAndFinancialYearOrderByIdDesc(companyId, fy)
                .orElseGet(() -> {
                    CastingPitchProfile cpp = new CastingPitchProfile();
                    cpp.setCastingCompanyId(companyId);
                    cpp.setFinancialYear(fy);
                    cpp.setMaxOffereesAllowed(DEFAULT_MAX_OFFEREES);
                    cpp.setCurrentOffereesCount(0);
                    cpp.setOffereeUserIdsJson("[]");
                    cpp.setAdminApprovalStatus("PENDING_REVIEW");
                    cpp.setCreatedAt(LocalDateTime.now());
                    cpp.setUpdatedAt(LocalDateTime.now());
                    return pitchProfileRepo.save(cpp);
                });
    }

    @Transactional(readOnly = true)
    public Optional<CastingPitchProfile> findExistingPitchProfile(Long companyId, String fyRaw) {
        String fy = notBlank(fyRaw) ? fyRaw.trim() : currentFinancialYear();
        return pitchProfileRepo.findFirstByCastingCompanyIdAndFinancialYearOrderByIdDesc(companyId, fy);
    }

    @Transactional
    public Map<String, Object> getCompanyPitchProfileSummary(CastingCompany company) {
        Optional<CastingPitchProfile> existing = findExistingPitchProfile(company.getId(), currentFinancialYear());
        CastingPitchProfile cpp = existing.orElseGet(() -> getOrCreatePitchProfile(company.getId(), currentFinancialYear()));
        return toPitchProfileMap(cpp, company, null);
    }

    @Transactional
    public Map<String, Object> submitCompanyPitchProfile(CastingCompany company, Map<String, Object> body) {
        String fy = nonBlank(str(body.get("financialYear")), currentFinancialYear());
        CastingPitchProfile cpp = getOrCreatePitchProfile(company.getId(), fy);

        Long projId = parseLong(body.get("projectId"));
        if (projId != null) cpp.setProjectId(projId);

        String incorpUrl = str(body.get("incorporationCertificateUrl"));
        String valuerUrl = str(body.get("registeredValuerReportUrl"));
        String boardUrl = str(body.get("boardResolutionUrl"));
        String finalIncorp = notBlank(incorpUrl) ? incorpUrl : cpp.getIncorporationCertificateUrl();
        String finalValuer = notBlank(valuerUrl) ? valuerUrl : cpp.getRegisteredValuerReportUrl();
        String finalBoard = notBlank(boardUrl) ? boardUrl : cpp.getBoardResolutionUrl();
        if (!notBlank(finalIncorp) || !notBlank(finalValuer) || !notBlank(finalBoard)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "All 3 Section 42 certificates (Incorporation Certificate, Registered Valuer Report, and Board Resolution) are required for Admin approval."
            );
        }
        boolean updatedDocs = false;
        if (notBlank(incorpUrl)) {
            cpp.setIncorporationCertificateUrl(truncate(incorpUrl, 500));
            updatedDocs = true;
        }
        if (notBlank(valuerUrl)) {
            cpp.setRegisteredValuerReportUrl(truncate(valuerUrl, 500));
            updatedDocs = true;
        }
        if (notBlank(boardUrl)) {
            cpp.setBoardResolutionUrl(truncate(boardUrl, 500));
            updatedDocs = true;
        }
        if (cpp.getMaxOffereesAllowed() <= 0) {
            cpp.setMaxOffereesAllowed(DEFAULT_MAX_OFFEREES);
        }
        if (updatedDocs || !"APPROVED".equalsIgnoreCase(cpp.getAdminApprovalStatus())) {
            cpp.setAdminApprovalStatus("PENDING_REVIEW");
        }
        cpp.setUpdatedAt(LocalDateTime.now());
        CastingPitchProfile saved = pitchProfileRepo.save(cpp);
        return toPitchProfileMap(saved, company, null);
    }

    /**
     * Checks Section 42 annual limit (default 200 unique offerees per FY) before unlocking a Deal Room
     * or issuing a formal PAS-4 private placement offer.
     */
    @Transactional
    public CastingPitchProfile enforceAndRecordSection42Offeree(Long companyId, Long investorUserId) {
        CastingPitchProfile cpp = getOrCreatePitchProfile(companyId, currentFinancialYear());
        Set<Long> offerees = new LinkedHashSet<>(parseLongList(cpp.getOffereeUserIdsJson()));
        if (investorUserId != null && !offerees.contains(investorUserId)) {
            int maxAllowed = cpp.getMaxOffereesAllowed() > 0 ? cpp.getMaxOffereesAllowed() : DEFAULT_MAX_OFFEREES;
            if (cpp.getCurrentOffereesCount() >= maxAllowed) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Section 42 Compliance Block: Maximum limit of " + maxAllowed
                                + " private placement offerees reached for FY " + cpp.getFinancialYear() + "."
                );
            }
            offerees.add(investorUserId);
            cpp.setOffereeUserIdsJson(writeJson(new ArrayList<>(offerees)));
            cpp.setCurrentOffereesCount(Math.max(cpp.getCurrentOffereesCount() + 1, offerees.size()));
            cpp.setUpdatedAt(LocalDateTime.now());
            cpp = pitchProfileRepo.save(cpp);
        }
        return cpp;
    }

    public boolean isMarketplacePitchAllowed(Long companyId) {
        if (companyId == null) return false;
        Optional<CastingPitchProfile> opt = pitchProfileRepo
                .findFirstByCastingCompanyIdAndFinancialYearOrderByIdDesc(companyId, currentFinancialYear());
        return opt.isPresent() && "APPROVED".equalsIgnoreCase(opt.get().getAdminApprovalStatus());
    }

    public boolean isProductionHousePitchAllowed(Long productionHouseId) {
        if (productionHouseId == null) return false;
        Optional<CastingPitchProfile> opt = pitchProfileRepo
                .findFirstByProductionHouseIdAndFinancialYearOrderByIdDesc(productionHouseId, currentFinancialYear());
        return opt.isPresent() && "APPROVED".equalsIgnoreCase(opt.get().getAdminApprovalStatus());
    }

    @Transactional
    public CastingPitchProfile getOrCreatePhPitchProfile(Long productionHouseId, String fyRaw) {
        String fy = notBlank(fyRaw) ? fyRaw.trim() : currentFinancialYear();
        return pitchProfileRepo.findFirstByProductionHouseIdAndFinancialYearOrderByIdDesc(productionHouseId, fy)
                .orElseGet(() -> {
                    CastingPitchProfile cpp = new CastingPitchProfile();
                    cpp.setProductionHouseId(productionHouseId);
                    cpp.setFinancialYear(fy);
                    cpp.setMaxOffereesAllowed(DEFAULT_MAX_OFFEREES);
                    cpp.setCurrentOffereesCount(0);
                    cpp.setOffereeUserIdsJson("[]");
                    cpp.setAdminApprovalStatus("PENDING_REVIEW");
                    cpp.setCreatedAt(LocalDateTime.now());
                    cpp.setUpdatedAt(LocalDateTime.now());
                    return pitchProfileRepo.save(cpp);
                });
    }

    @Transactional
    public Map<String, Object> getProductionHousePitchProfileSummary(ProductionHouse ph) {
        CastingPitchProfile cpp = getOrCreatePhPitchProfile(ph.getId(), currentFinancialYear());
        return toPitchProfileMapForPh(cpp, ph, null);
    }

    @Transactional
    public Map<String, Object> submitProductionHousePitchProfile(ProductionHouse ph, Map<String, Object> body) {
        String fy = nonBlank(str(body.get("financialYear")), currentFinancialYear());
        CastingPitchProfile cpp = getOrCreatePhPitchProfile(ph.getId(), fy);

        Long projId = parseLong(body.get("projectId"));
        if (projId != null) cpp.setProductionProjectId(projId);

        String incorpUrl = str(body.get("incorporationCertificateUrl"));
        String valuerUrl = str(body.get("registeredValuerReportUrl"));
        String boardUrl = str(body.get("boardResolutionUrl"));
        String finalIncorp = notBlank(incorpUrl) ? incorpUrl : cpp.getIncorporationCertificateUrl();
        String finalValuer = notBlank(valuerUrl) ? valuerUrl : cpp.getRegisteredValuerReportUrl();
        String finalBoard = notBlank(boardUrl) ? boardUrl : cpp.getBoardResolutionUrl();
        if (!notBlank(finalIncorp) || !notBlank(finalValuer) || !notBlank(finalBoard)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "All 3 Section 42 certificates (Incorporation Certificate, Registered Valuer Report, and Board Resolution) are required for Admin approval."
            );
        }
        boolean updatedDocs = false;
        if (notBlank(incorpUrl)) {
            cpp.setIncorporationCertificateUrl(truncate(incorpUrl, 500));
            updatedDocs = true;
        }
        if (notBlank(valuerUrl)) {
            cpp.setRegisteredValuerReportUrl(truncate(valuerUrl, 500));
            updatedDocs = true;
        }
        if (notBlank(boardUrl)) {
            cpp.setBoardResolutionUrl(truncate(boardUrl, 500));
            updatedDocs = true;
        }
        if (cpp.getMaxOffereesAllowed() <= 0) {
            cpp.setMaxOffereesAllowed(DEFAULT_MAX_OFFEREES);
        }
        if (updatedDocs || !"APPROVED".equalsIgnoreCase(cpp.getAdminApprovalStatus())) {
            cpp.setAdminApprovalStatus("PENDING_REVIEW");
        }
        cpp.setUpdatedAt(LocalDateTime.now());
        CastingPitchProfile saved = pitchProfileRepo.save(cpp);
        ProductionProject pProj = (saved.getProductionProjectId() != null && prodProjectRepo != null)
                ? prodProjectRepo.findById(saved.getProductionProjectId()).orElse(null) : null;
        return toPitchProfileMapForPh(saved, ph, pProj);
    }

    @Transactional
    public CastingPitchProfile enforceAndRecordSection42OffereeForPh(Long productionHouseId, Long investorUserId) {
        CastingPitchProfile cpp = getOrCreatePhPitchProfile(productionHouseId, currentFinancialYear());
        Set<Long> offerees = new LinkedHashSet<>(parseLongList(cpp.getOffereeUserIdsJson()));
        if (investorUserId != null && !offerees.contains(investorUserId)) {
            int maxAllowed = cpp.getMaxOffereesAllowed() > 0 ? cpp.getMaxOffereesAllowed() : DEFAULT_MAX_OFFEREES;
            if (cpp.getCurrentOffereesCount() >= maxAllowed) {
                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "Section 42 Compliance Block: Maximum limit of " + maxAllowed
                                + " private placement offerees reached for FY " + cpp.getFinancialYear() + "."
                );
            }
            offerees.add(investorUserId);
            cpp.setOffereeUserIdsJson(writeJson(new ArrayList<>(offerees)));
            cpp.setCurrentOffereesCount(Math.max(cpp.getCurrentOffereesCount() + 1, offerees.size()));
            cpp.setUpdatedAt(LocalDateTime.now());
            cpp = pitchProfileRepo.save(cpp);
        }
        return cpp;
    }

    // ==================== SUPER ADMIN MODERATION & KYC QUEUE ====================

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminComplianceQueue() {
        List<InvestorProfile> investors = investorProfileRepo.findAll();
        List<Map<String, Object>> kycQueue = new ArrayList<>();
        long pendingKyc = 0;
        for (InvestorProfile ip : investors) {
            UserAccount u = ip.getUserAccount();
            String status = nonBlank(ip.getKycStatus(), "PENDING_REVIEW").toUpperCase(Locale.ROOT);
            if ("PENDING_REVIEW".equals(status)) pendingKyc++;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("investorProfileId", ip.getId());
            row.put("userId", u != null ? u.getId() : null);
            row.put("investorName", nonBlank(ip.getInvestorName(), u != null ? u.getFullName() : "Investor"));
            row.put("firmName", nonBlank(ip.getFirmName(), ""));
            row.put("email", u != null ? u.getEmail() : "");
            row.put("panOrCin", nonBlank(ip.getPanOrCin(), ""));
            row.put("investorType", nonBlank(ip.getInvestorType(), nonBlank(ip.getInvestmentModel(), "INDIVIDUAL")));
            row.put("registeredBankName", nonBlank(ip.getRegisteredBankName(), ""));
            row.put("registeredBankAccountLast4", nonBlank(ip.getRegisteredBankAccountLast4(), ""));
            row.put("registeredBankIfsc", nonBlank(ip.getRegisteredBankIfsc(), ""));
            row.put("kycStatus", status);
            row.put("kycRemarks", nonBlank(ip.getKycRemarks(), ""));
            row.put("kycReviewedBy", nonBlank(ip.getKycReviewedBy(), ""));
            row.put("kycReviewedByAdminAt", ip.getKycReviewedByAdminAt() != null ? ip.getKycReviewedByAdminAt().toString() : "");
            row.put("verified", ip.isVerified());
            row.put("documentType", u != null ? nonBlank(u.getDocumentType(), "") : "");
            row.put("documentNumber", u != null ? nonBlank(u.getDocumentNumber(), "") : "");
            row.put("documentFileName", u != null ? nonBlank(u.getDocumentFileName(), "") : "");
            row.put("documentUrl", (u != null && u.getDocumentFileName() != null && !u.getDocumentFileName().isBlank())
                    ? ("/api/admin/verifications/" + u.getId() + "/document") : "");
            kycQueue.add(row);
        }

        List<CastingPitchProfile> pitches = pitchProfileRepo.findAllByOrderByUpdatedAtDescIdDesc();
        Map<Long, CastingCompany> compMap = new HashMap<>();
        companyRepo.findAll().forEach(c -> compMap.put(c.getId(), c));
        Map<Long, CastingProject> projMap = new HashMap<>();
        projectRepo.findAll().forEach(p -> projMap.put(p.getId(), p));
        Map<Long, ProductionHouse> phMap = new HashMap<>();
        if (phRepo != null) phRepo.findAll().forEach(ph -> phMap.put(ph.getId(), ph));
        Map<Long, ProductionProject> pProjMap = new HashMap<>();
        if (prodProjectRepo != null) prodProjectRepo.findAll().forEach(pp -> pProjMap.put(pp.getId(), pp));

        List<Map<String, Object>> pitchQueue = new ArrayList<>();
        long pendingPitches = 0;
        for (CastingPitchProfile cpp : pitches) {
            if ("PENDING_REVIEW".equalsIgnoreCase(cpp.getAdminApprovalStatus())) pendingPitches++;
            if (cpp.getProductionHouseId() != null) {
                ProductionHouse ph = phMap.get(cpp.getProductionHouseId());
                ProductionProject pp = cpp.getProductionProjectId() != null ? pProjMap.get(cpp.getProductionProjectId()) : null;
                pitchQueue.add(toPitchProfileMapForPh(cpp, ph, pp));
            } else {
                CastingCompany c = compMap.get(cpp.getCastingCompanyId());
                CastingProject p = cpp.getProjectId() != null ? projMap.get(cpp.getProjectId()) : null;
                pitchQueue.add(toPitchProfileMap(cpp, c, p));
            }
        }

        List<Map<String, Object>> uploadedDocuments = userAccountRepo.findAll().stream()
                .filter(u -> u.getRole() != null && u.getRole() != UserRole.ADMIN)
                .filter(u -> u.getDocumentFileName() != null && !u.getDocumentFileName().isBlank())
                .sorted(Comparator.comparing(UserAccount::getId).reversed())
                .map(u -> {
                    Map<String, Object> doc = new LinkedHashMap<>();
                    doc.put("userId", u.getId());
                    doc.put("fullName", nonBlank(u.getFullName(), "User"));
                    doc.put("organizationName", nonBlank(u.getOrganizationName(), ""));
                    doc.put("email", nonBlank(u.getEmail(), ""));
                    doc.put("role", u.getRole().name());
                    doc.put("roleLabel", (u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.USER)
                            ? "Professionals & Users" : u.getRole().getDisplayName());
                    doc.put("documentType", nonBlank(u.getDocumentType(), "Verification Document"));
                    doc.put("documentNumber", nonBlank(u.getDocumentNumber(), ""));
                    doc.put("documentFileName", u.getDocumentFileName());
                    doc.put("documentUrl", "/api/admin/verifications/" + u.getId() + "/document");
                    doc.put("verificationStatus", u.getVerificationStatus() != null ? u.getVerificationStatus().name() : "APPROVED");
                    return doc;
                })
                .toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("investorKycQueue", kycQueue);
        out.put("castingPitchProfiles", pitchQueue);
        out.put("uploadedDocuments", uploadedDocuments);
        out.put("pendingInvestorKycCount", pendingKyc);
        out.put("pendingPitchProfilesCount", pendingPitches);
        return out;
    }

    @Transactional
    public Map<String, Object> reviewInvestorKyc(Long investorProfileId, boolean approve, String remarks, String adminEmail) {
        InvestorProfile ip = investorProfileRepo.findById(investorProfileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investor profile not found."));
        String status = approve ? "APPROVED" : "REJECTED";
        ip.setKycStatus(status);
        ip.setKycRemarks(truncate(str(remarks), 500));
        ip.setKycReviewedBy(truncate(nonBlank(adminEmail, "Super Admin"), 150));
        ip.setKycReviewedByAdminAt(LocalDateTime.now());
        ip.setVerified(approve);
        ip.setUpdatedAt(LocalDateTime.now());
        InvestorProfile saved = investorProfileRepo.save(ip);

        UserAccount invUser = saved.getUserAccount();
        if (invUser != null) {
            if (approve) {
                invUser.setVerificationStatus(VerificationStatus.APPROVED);
                userAccountRepo.save(invUser);
            }
            vendorNotificationRepo.save(new VendorNotification(
                    invUser,
                    approve ? "Investor KYC & Bank Account Approved" : "Investor KYC Rejected",
                    approve
                            ? "Super Admin verified your PAN/CIN and registered bank ending in "
                                    + nonBlank(saved.getRegisteredBankAccountLast4(), "****") + "."
                            : "Super Admin rejected your KYC submission." + (notBlank(remarks) ? " Reason: " + remarks : ""),
                    approve ? "INVESTOR_KYC_APPROVED" : "INVESTOR_KYC_REJECTED",
                    saved.getId()
            ));
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("investorProfileId", saved.getId());
        res.put("kycStatus", saved.getKycStatus());
        res.put("kycRemarks", nonBlank(saved.getKycRemarks(), ""));
        res.put("kycReviewedByAdminAt", saved.getKycReviewedByAdminAt() != null ? saved.getKycReviewedByAdminAt().toString() : "");
        res.put("verified", saved.isVerified());
        return res;
    }

    @Transactional
    public Map<String, Object> reviewPitchProfile(Long pitchProfileId, boolean approve, String remarks, String adminEmail) {
        CastingPitchProfile cpp = pitchProfileRepo.findById(pitchProfileId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Casting pitch profile not found."));
        cpp.setAdminApprovalStatus(approve ? "APPROVED" : "REJECTED");
        cpp.setAdminRemarks(truncate(str(remarks), 500));
        cpp.setReviewedBy(truncate(nonBlank(adminEmail, "Super Admin"), 150));
        cpp.setReviewedAt(LocalDateTime.now());
        cpp.setUpdatedAt(LocalDateTime.now());
        CastingPitchProfile saved = pitchProfileRepo.save(cpp);

        if (saved.getProductionHouseId() != null && phRepo != null) {
            ProductionHouse ph = phRepo.findById(saved.getProductionHouseId()).orElse(null);
            ProductionProject pProj = (saved.getProductionProjectId() != null && prodProjectRepo != null)
                    ? prodProjectRepo.findById(saved.getProductionProjectId()).orElse(null) : null;
            notifyPhParties(
                    ph,
                    approve ? "Section 42 Pitch Profile Approved" : "Section 42 Pitch Profile Rejected",
                    approve
                            ? "Super Admin verified your incorporation docs, Board Resolution, and Valuer Report for FY " + saved.getFinancialYear() + "."
                            : "Super Admin rejected your Section 42 Pitch Profile." + (notBlank(remarks) ? " Reason: " + remarks : ""),
                    approve ? "PITCH_PROFILE_APPROVED" : "PITCH_PROFILE_REJECTED",
                    saved.getId()
            );
            if (approve && ph != null) {
                dispatchApprovedPhFundraisingAutoPitches(ph);
            }
            return toPitchProfileMapForPh(saved, ph, pProj);
        }

        CastingCompany company = saved.getCastingCompanyId() != null
                ? companyRepo.findById(saved.getCastingCompanyId()).orElse(null) : null;
        CastingProject proj = saved.getProjectId() != null ? projectRepo.findById(saved.getProjectId()).orElse(null) : null;
        notifyCompanyParties(
                company,
                approve ? "Section 42 Pitch Profile Approved" : "Section 42 Pitch Profile Rejected",
                approve
                        ? "Super Admin verified your incorporation docs, Board Resolution, and Valuer Report for FY " + saved.getFinancialYear() + "."
                        : "Super Admin rejected your Section 42 Pitch Profile." + (notBlank(remarks) ? " Reason: " + remarks : ""),
                approve ? "PITCH_PROFILE_APPROVED" : "PITCH_PROFILE_REJECTED",
                saved.getId()
        );
        if (approve && company != null) {
            dispatchApprovedFundraisingAutoPitches(company);
        }
        return toPitchProfileMap(saved, company, proj);
    }

    private void dispatchApprovedPhFundraisingAutoPitches(ProductionHouse ph) {
        if (prodProjectRepo == null) return;
        List<FundraisingRequest> approvedReqs = fundraisingRepo.findByProductionHouseIdOrderBySubmittedAtDescIdDesc(ph.getId());
        for (FundraisingRequest fr : approvedReqs) {
            if (!"APPROVED".equalsIgnoreCase(fr.getStatus()) || fr.getTargetInvestorUserId() == null) continue;
            ProductionProject p = fr.getProductionProjectId() != null
                    ? prodProjectRepo.findById(fr.getProductionProjectId()).orElse(null) : null;
            if (p == null || !"APPROVED".equalsIgnoreCase(p.getFundraisingApprovalStatus()) || !p.isOpenForInvestment()) continue;
            UserAccount investor = userAccountRepo.findById(fr.getTargetInvestorUserId())
                    .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                    .orElse(null);
            if (investor == null) continue;
            boolean alreadySent = requestRepo.findByProductionHouseIdOrderByIdDesc(ph.getId()).stream()
                    .anyMatch(r -> Objects.equals(r.getProductionProjectId(), p.getId())
                            && Objects.equals(r.getInvestorUserId(), investor.getId()));
            if (alreadySent) continue;

            BigDecimal askAmt = fr.getRequiredInvestmentAmount() != null ? fr.getRequiredInvestmentAmount() : p.getFundingGoal();
            if (askAmt == null || askAmt.compareTo(BigDecimal.ZERO) <= 0) continue;

            InvestmentRequest req = new InvestmentRequest();
            req.setRequestCode("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            req.setProjectId(p.getId());
            req.setProductionProjectId(p.getId());
            req.setProductionHouseId(ph.getId());
            req.setInvestorUserId(investor.getId());
            req.setAskAmount(askAmt);
            req.setProposedTerms(truncate(nonBlank(fr.getProposedTerms(), nonBlank(fr.getExpectedReturns(), "Equity / Revenue Share")), 1500));
            req.setPitchMessage(truncate(nonBlank(fr.getInvestmentProposal(), nonBlank(fr.getInvestmentPurpose(), "Fundraising pitch approved by Admin.")), 3000));
            req.setStatus("PENDING");
            req.setCreatedAt(LocalDateTime.now());
            req.setUpdatedAt(LocalDateTime.now());
            InvestmentRequest savedReq = requestRepo.save(req);

            vendorNotificationRepo.save(new VendorNotification(
                    investor,
                    "New Investment Pitch: " + p.getProjectTitle(),
                    ph.getCompanyName() + " sent you a direct pitch requesting ₹" + askAmt.toPlainString() + ".",
                    "COMPANY_PITCH",
                    savedReq.getId()
            ));
        }
    }

    private void dispatchApprovedFundraisingAutoPitches(CastingCompany company) {
        List<FundraisingRequest> approvedReqs = fundraisingRepo.findByCompanyIdOrderBySubmittedAtDescIdDesc(company.getId());
        for (FundraisingRequest fr : approvedReqs) {
            if (!"APPROVED".equalsIgnoreCase(fr.getStatus()) || fr.getTargetInvestorUserId() == null) continue;
            CastingProject p = fr.getProject();
            if (p == null || !"APPROVED".equalsIgnoreCase(p.getFundraisingApprovalStatus()) || !p.isOpenForInvestment()) continue;
            UserAccount investor = userAccountRepo.findById(fr.getTargetInvestorUserId())
                    .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                    .orElse(null);
            if (investor == null) continue;
            boolean alreadySent = requestRepo.findByCastingCompanyIdOrderByIdDesc(company.getId()).stream()
                    .anyMatch(r -> Objects.equals(r.getProjectId(), p.getId())
                            && Objects.equals(r.getInvestorUserId(), investor.getId()));
            if (alreadySent) continue;

            BigDecimal askAmt = fr.getRequiredInvestmentAmount() != null ? fr.getRequiredInvestmentAmount() : p.getFundingGoal();
            if (askAmt == null || askAmt.compareTo(BigDecimal.ZERO) <= 0) continue;

            InvestmentRequest req = new InvestmentRequest();
            req.setRequestCode("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            req.setProjectId(p.getId());
            req.setCastingCompanyId(company.getId());
            req.setInvestorUserId(investor.getId());
            req.setAskAmount(askAmt);
            req.setProposedTerms(truncate(nonBlank(fr.getProposedTerms(), nonBlank(fr.getExpectedReturns(), "Equity / Revenue Share")), 1500));
            req.setPitchMessage(truncate(nonBlank(fr.getInvestmentProposal(), nonBlank(fr.getInvestmentPurpose(), "Fundraising pitch approved by Admin.")), 3000));
            req.setStatus("PENDING");
            req.setCreatedAt(LocalDateTime.now());
            req.setUpdatedAt(LocalDateTime.now());
            InvestmentRequest savedReq = requestRepo.save(req);

            vendorNotificationRepo.save(new VendorNotification(
                    investor,
                    "New Investment Pitch: " + p.getProjectTitle(),
                    company.getCompanyName() + " sent you a direct pitch requesting ₹" + askAmt.toPlainString() + ".",
                    "COMPANY_PITCH",
                    savedReq.getId()
            ));
        }
    }

    // ==================== DEAL ROOM UNLOCK & PAS-4 OFFER ====================

    @Transactional
    public Map<String, Object> unlockDealRoomAndIssueOffer(CastingCompany company, Long reqOrDealId, Map<String, Object> body) {
        if (!isMarketplacePitchAllowed(company.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Section 42 Pitch Profile certificates must be approved by Super Admin before unlocking a Deal Room."
            );
        }
        DealPair pair = resolveCompanyPair(company.getId(), reqOrDealId);
        InvestmentRequest req = pair.request;
        InvestmentDeal deal = pair.deal;

        CastingProject proj = projectRepo.findById(req != null ? req.getProjectId() : deal.getProjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        if (!"APPROVED".equalsIgnoreCase(proj.getFundraisingApprovalStatus()) || !proj.isOpenForInvestment()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Fundraising request must be approved by Super Admin before unlocking a Deal Room."
            );
        }

        // Enforce Section 42 200-offeree annual limit
        CastingPitchProfile cpp = enforceAndRecordSection42Offeree(company.getId(), req != null ? req.getInvestorUserId() : deal.getInvestorUserId());

        Long investorUserId = req != null ? req.getInvestorUserId() : deal.getInvestorUserId();

        if (deal == null) {
            deal = createSynchronizedDeal(proj, company.getId(), investorUserId, req.getId(), req.getProposedTerms());
        }
        String pas4Url = str(body.get("pas4OfferLetterUrl"));
        boolean issueFormalOffer = notBlank(pas4Url) || Boolean.TRUE.equals(body.get("issuePas4Offer"));

        String nextReqStatus = issueFormalOffer ? "TERM_SHEET_ISSUED" : "DEAL_ROOM_UNLOCKED";
        if (req != null) {
            if (!isAtOrBeyond(req.getStatus(), nextReqStatus)) {
                req.setStatus(nextReqStatus);
            }
            if (notBlank(pas4Url)) req.setPas4OfferLetterUrl(truncate(pas4Url, 500));
            req.setUpdatedAt(LocalDateTime.now());
            req = requestRepo.save(req);
        }
        if (notBlank(pas4Url)) deal.setPas4OfferLetterUrl(truncate(pas4Url, 500));
        if (!Set.of("COMMITTED", "FUNDED").contains(str(deal.getDealStage()).toUpperCase(Locale.ROOT))) {
            deal.setDealStage(issueFormalOffer ? "TERM_SHEET" : "DUE_DILIGENCE");
        }
        deal.setUpdatedAt(LocalDateTime.now());
        deal = dealRepo.save(deal);

        final Long notifRefId = dealIdOrReqId(req, deal);
        userAccountRepo.findById(investorUserId).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                issueFormalOffer ? "PAS-4 Offer Letter Issued: " + proj.getProjectTitle() : "Deal Room Unlocked: " + proj.getProjectTitle(),
                company.getCompanyName() + (issueFormalOffer
                        ? " issued a private placement PAS-4 offer & unlocked the Deal Room."
                        : " approved your Deal Room access (Watermarked Financials, Q&A & Call Scheduler active)."),
                issueFormalOffer ? "PAS4_OFFER_ISSUED" : "DEAL_ROOM_UNLOCKED",
                notifRefId
        )));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", req != null ? req.getStatus() : nextReqStatus);
        out.put("requestId", req != null ? req.getId() : null);
        out.put("dealId", deal.getId());
        out.put("pas4OfferLetterUrl", nonBlank(req != null ? req.getPas4OfferLetterUrl() : deal.getPas4OfferLetterUrl(), ""));
        out.put("currentOffereesCount", cpp.getCurrentOffereesCount());
        out.put("maxOffereesAllowed", cpp.getMaxOffereesAllowed());
        out.put("financialYear", cpp.getFinancialYear());
        return out;
    }

    // ==================== WATERMARK & DEAL ROOM AUDIT LOG ====================

    @Transactional
    public Map<String, Object> recordAuditEvent(
            UserAccount investorUser,
            Long dealOrReqId,
            HttpServletRequest httpReq,
            Map<String, Object> body
    ) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        DealPair pair = resolveInvestorPair(investorUser.getId(), dealOrReqId);

        String action = str(body.get("actionType")).toUpperCase(Locale.ROOT);
        if (!VALID_AUDIT_ACTIONS.contains(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid audit actionType: " + action);
        }
        String ip = extractClientIp(httpReq);
        String ua = httpReq != null ? truncate(nonBlank(httpReq.getHeader("User-Agent"), "EntertainmentWorld-Web"), 500) : "EntertainmentWorld-Web";

        DealRoomAuditLog log = new DealRoomAuditLog();
        log.setRequestId(pair.request != null ? pair.request.getId() : null);
        log.setDealId(pair.deal != null ? pair.deal.getId() : null);
        log.setInvestorId(investorUser.getId());
        log.setDocumentId(truncate(nonBlank(str(body.get("documentId")), "PITCH-DECK"), 120));
        log.setDocumentName(truncate(nonBlank(str(body.get("documentName")), "Confidential Deal Document"), 200));
        log.setActionType(action);
        log.setIpAddress(truncate(ip, 64));
        log.setUserAgent(ua);
        log.setCreatedAt(LocalDateTime.now());
        DealRoomAuditLog saved = auditLogRepo.save(log);

        if ("VIEWED_DECK".equals(action) && pair.request != null
                && Set.of("PENDING", "REQUEST_SENT").contains(str(pair.request.getStatus()).toUpperCase(Locale.ROOT))) {
            pair.request.setStatus("VIEWED");
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }

        Map<String, Object> out = toAuditLogMap(saved, profile, investorUser);
        out.put("watermarkText", formatWatermark(profile, investorUser, ip, saved.getCreatedAt()));
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAuditLogsForCompany(CastingCompany company, Long dealOrReqId) {
        DealPair pair = resolveCompanyPair(company.getId(), dealOrReqId);
        return fetchMergedAuditLogs(pair);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getWatermarkContext(UserAccount investorUser, HttpServletRequest httpReq) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String ip = extractClientIp(httpReq);
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("investorName", nonBlank(profile.getInvestorName(), investorUser.getFullName()));
        out.put("panOrCin", nonBlank(profile.getPanOrCin(), "ID-" + investorUser.getId()));
        out.put("ipAddress", ip);
        out.put("timestamp", now.toString());
        out.put("watermarkText", formatWatermark(profile, investorUser, ip, now));
        return out;
    }

    // ==================== IN-APP DEAL Q&A & MEETING SCHEDULER ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listQaMessages(UserAccount actor, CastingCompany maybeCompany, Long dealOrReqId) {
        DealPair pair = maybeCompany != null
                ? resolveCompanyPair(maybeCompany.getId(), dealOrReqId)
                : resolveInvestorPair(actor.getId(), dealOrReqId);
        return fetchMergedQaMessages(pair);
    }

    @Transactional
    public Map<String, Object> postQaOrScheduleCall(
            UserAccount actor,
            CastingCompany maybeCompany,
            Long dealOrReqId,
            Map<String, Object> body
    ) {
        boolean isCompany = maybeCompany != null;
        DealPair pair = isCompany
                ? resolveCompanyPair(maybeCompany.getId(), dealOrReqId)
                : resolveInvestorPair(actor.getId(), dealOrReqId);

        String messageText = str(body.get("messageText"));
        String attachmentUrl = truncate(str(body.get("attachmentUrl")), 500);
        String meetingDate = truncate(str(body.get("meetingDate")), 32);
        String meetingTime = truncate(str(body.get("meetingTime")), 32);
        String meetingLink = truncate(str(body.get("meetingLink")), 500);

        boolean hasMeeting = notBlank(meetingDate) || notBlank(meetingLink);
        if (messageText.isBlank() && attachmentUrl.isBlank() && !hasMeeting) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a Q&A message, attachment, or pitch call slot details.");
        }
        if (hasMeeting && messageText.isBlank()) {
            messageText = "Proposed Pitch Call Slot: " + nonBlank(meetingDate, "TBD")
                    + (notBlank(meetingTime) ? " at " + meetingTime : "")
                    + (notBlank(meetingLink) ? " (" + meetingLink + ")" : "");
        }

        DealQaMessage msg = new DealQaMessage();
        msg.setRequestId(pair.request != null ? pair.request.getId() : null);
        msg.setDealId(pair.deal != null ? pair.deal.getId() : null);
        msg.setSenderRole(isCompany ? "CASTING_COMPANY" : "INVESTOR");
        msg.setSenderId(actor != null ? actor.getId() : maybeCompany.getId());
        msg.setSenderName(isCompany
                ? truncate(maybeCompany.getCompanyName(), 150)
                : truncate(nonBlank(actor.getFullName(), "Investor"), 150));
        msg.setMessageText(messageText);
        msg.setAttachmentUrl(attachmentUrl);
        msg.setMeetingDate(meetingDate);
        msg.setMeetingTime(meetingTime);
        msg.setMeetingLink(meetingLink);
        msg.setCreatedAt(LocalDateTime.now());
        DealQaMessage saved = qaMessageRepo.save(msg);

        if (hasMeeting) {
            if (pair.deal != null) {
                pair.deal.setProposedMeetingDate(meetingDate);
                pair.deal.setProposedMeetingTime(meetingTime);
                pair.deal.setProposedMeetingLink(meetingLink);
                pair.deal.setProposedMeetingStatus(Boolean.TRUE.equals(body.get("confirmMeeting")) ? "CONFIRMED" : "PROPOSED");
                pair.deal.setUpdatedAt(LocalDateTime.now());
                dealRepo.save(pair.deal);
            }
            if (pair.request != null && !isAtOrBeyond(pair.request.getStatus(), "MEETING_SCHEDULED")) {
                pair.request.setStatus("MEETING_SCHEDULED");
                pair.request.setUpdatedAt(LocalDateTime.now());
                requestRepo.save(pair.request);
            }
        }

        String projTitle = resolveProjectTitle(pair);
        String title = hasMeeting ? "Pitch Call Slot Updated: " + projTitle : "New Deal Room Q&A Message: " + projTitle;
        final String summarySnippet = truncate(messageText, 180);
        if (isCompany) {
            userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                    inv, title, maybeCompany.getCompanyName() + ": " + summarySnippet,
                    hasMeeting ? "DEAL_MEETING_SCHEDULED" : "DEAL_QA_MESSAGE", dealIdOrReqId(pair.request, pair.deal)
            )));
        } else {
            notifyPairOwner(pair, title,
                    (actor != null ? actor.getFullName() : "Investor") + ": " + summarySnippet,
                    hasMeeting ? "DEAL_MEETING_SCHEDULED" : "DEAL_QA_MESSAGE",
                    dealIdOrReqId(pair.request, pair.deal));
        }

        return toQaMessageMap(saved);
    }

    // ==================== STRICT BANK MATCHING & ESCROW PAYMENT ====================

    @Transactional
    public Map<String, Object> submitEscrowPayment(
            UserAccount investorUser,
            Long dealOrReqId,
            HttpServletRequest httpReq,
            Map<String, Object> body
    ) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String regLast4 = digitsOnly(str(profile.getRegisteredBankAccountLast4()));
        if (regLast4.length() != 4) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Please register your verified 4-digit bank account & IFSC in Investor KYC Profile before making a transfer.");
        }

        String remLast4 = digitsOnly(str(body.get("remitterBankAccountLast4")));
        String remIfsc = str(body.get("remitterIfsc")).toUpperCase(Locale.ROOT);
        String utr = truncate(str(body.get("transactionReferenceUtr")), 100);
        BigDecimal amountPaid = parseBigDecimal(body.get("amountPaid"));
        String receiptUrl = truncate(str(body.get("bankReceiptUrl")), 500);

        if (!regLast4.equals(remLast4)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Bank Account Mismatch: Section 42 rules require transfers ONLY from your registered bank account ending in ["
                            + regLast4 + "]. Third-party transfers are strictly prohibited.");
        }
        String regIfsc = str(profile.getRegisteredBankIfsc()).toUpperCase(Locale.ROOT);
        if (!regIfsc.isBlank() && (!remIfsc.equalsIgnoreCase(regIfsc))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "IFSC Mismatch: Remitter IFSC (" + (remIfsc.isBlank() ? "blank" : remIfsc)
                            + ") does not match your KYC registered IFSC (" + regIfsc + ").");
        }
        if (utr.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Transaction Reference / UTR number is required.");
        }
        if (amountPaid == null || amountPaid.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid transfer amount paid (> 0) is required.");
        }

        DealPair pair = resolveInvestorPair(investorUser.getId(), dealOrReqId);
        String projTitle = resolveProjectTitle(pair);

        InvestmentTransaction tx = new InvestmentTransaction();
        tx.setRequestId(pair.request != null ? pair.request.getId() : null);
        tx.setDealId(pair.deal != null ? pair.deal.getId() : null);
        tx.setInvestorUserId(investorUser.getId());
        tx.setCastingCompanyId(pair.companyId());
        tx.setProductionHouseId(pair.productionHouseId());
        tx.setProjectId(pair.projectId());
        tx.setRemitterBankAccountLast4(remLast4);
        tx.setRemitterIfsc(truncate(remIfsc.isBlank() ? nonBlank(regIfsc, "VERIFIED") : remIfsc, 20));
        tx.setTransactionReferenceUtr(utr);
        tx.setAmountPaid(amountPaid.setScale(2, RoundingMode.HALF_UP));
        tx.setBankReceiptUrl(receiptUrl);
        tx.setStatus("SUBMITTED");
        tx.setCreatedAt(LocalDateTime.now());
        InvestmentTransaction savedTx = txRepo.save(tx);

        if (pair.request != null) {
            pair.request.setStatus("PAYMENT_SUBMITTED");
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }
        if (pair.deal != null) {
            pair.deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(pair.deal);
        }

        DealRoomAuditLog log = new DealRoomAuditLog();
        log.setRequestId(pair.request != null ? pair.request.getId() : null);
        log.setDealId(pair.deal != null ? pair.deal.getId() : null);
        log.setInvestorId(investorUser.getId());
        log.setDocumentId("ESCROW-" + utr);
        log.setDocumentName("Escrow UTR Transfer ₹" + amountPaid.toPlainString());
        log.setActionType("SUBMITTED_UTR");
        log.setIpAddress(truncate(extractClientIp(httpReq), 64));
        log.setUserAgent(httpReq != null ? truncate(nonBlank(httpReq.getHeader("User-Agent"), "EntertainmentWorld-Web"), 500) : "EntertainmentWorld-Web");
        log.setCreatedAt(LocalDateTime.now());
        auditLogRepo.save(log);

        notifyPairOwner(
                pair,
                "Escrow Payment Submitted: UTR " + utr,
                nonBlank(profile.getInvestorName(), investorUser.getFullName()) + " submitted ₹" + amountPaid.toPlainString()
                        + " from KYC-matched bank ending in " + regLast4 + " for '" + projTitle + "'. Confirm receipt after bank verification.",
                "PAYMENT_SUBMITTED",
                dealIdOrReqId(pair.request, pair.deal)
        );

        Map<String, Object> out = toTxMap(savedTx);
        out.put("status", "PAYMENT_SUBMITTED");
        out.put("complianceStatus", "PAYMENT_SUBMITTED");
        return out;
    }

    // ==================== CONFIRM RECEIPT (60-DAY TIMER), PAS-3 ALLOTMENT, CAP TABLE, REFUND ====================

    @Transactional
    public Map<String, Object> confirmFundsReceipt(CastingCompany company, Long dealOrReqId, Map<String, Object> body) {
        DealPair pair = resolveCompanyPair(company.getId(), dealOrReqId);
        List<InvestmentTransaction> txs = fetchMergedTransactions(pair);
        InvestmentTransaction targetTx = txs.stream()
                .filter(t -> !"REFUNDED".equalsIgnoreCase(t.getStatus()) && !"REJECTED".equalsIgnoreCase(t.getStatus()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "No submitted escrow bank transfer found to confirm."));

        targetTx.setStatus("CONFIRMED");
        targetTx.setConfirmedAt(LocalDateTime.now());
        txRepo.save(targetTx);

        LocalDate deadline = LocalDate.now().plusDays(ALLOTMENT_STATUTORY_DAYS);
        if (pair.request != null) {
            pair.request.setStatus("PAYMENT_CONFIRMED");
            pair.request.setAllotmentDeadlineDate(deadline);
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }

        CastingProject proj = projectRepo.findById(pair.projectId()).orElse(null);
        InvestmentDeal deal = pair.deal;
        if (deal == null && proj != null) {
            deal = createSynchronizedDeal(proj, company.getId(), pair.investorUserId(),
                    pair.request != null ? pair.request.getId() : null,
                    pair.request != null ? pair.request.getProposedTerms() : "");
        }
        if (deal != null) {
            BigDecimal confirmedSum = fetchMergedTransactions(pair).stream()
                    .filter(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus()) && t.getAmountPaid() != null)
                    .map(InvestmentTransaction::getAmountPaid)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (deal.getCommittedAmount() == null || deal.getCommittedAmount().compareTo(confirmedSum) < 0) {
                deal.setCommittedAmount(confirmedSum);
            }
            deal.setDealStage("COMMITTED");
            deal.setAllotmentDeadlineDate(deadline);
            deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(deal);
        }
        recomputeProjectAmountRaised(proj);

        final Long refId = dealIdOrReqId(pair.request, deal);
        final String projTitle = proj != null ? proj.getProjectTitle() : "Project";
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Funds Confirmed — 60-Day Allotment Window Active",
                company.getCompanyName() + " confirmed receipt of UTR " + targetTx.getTransactionReferenceUtr()
                        + " for '" + projTitle + "'. Statutory share allotment due by " + deadline + ".",
                "PAYMENT_CONFIRMED",
                refId
        )));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("complianceStatus", "PAYMENT_CONFIRMED");
        out.put("status", "PAYMENT_CONFIRMED");
        out.put("allotmentDeadlineDate", deadline.toString());
        out.put("allotmentDaysRemaining", ChronoUnit.DAYS.between(LocalDate.now(), deadline));
        out.put("fundsWithdrawalLocked", true);
        out.put("confirmedTransaction", toTxMap(targetTx));
        return out;
    }

    @Transactional
    public Map<String, Object> uploadAllotmentProof(CastingCompany company, Long dealOrReqId, Map<String, Object> body) {
        String pas3Url = truncate(str(body.get("pas3FilingUrl")), 500);
        String certUrl = truncate(str(body.get("shareCertificateUrl")), 500);
        if (pas3Url.isBlank() || certUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Both PAS-3 ROC filing URL/file and Signed Share Certificate URL/file are required.");
        }

        DealPair pair = resolveCompanyPair(company.getId(), dealOrReqId);
        if (pair.request != null) {
            pair.request.setPas3FilingUrl(pas3Url);
            pair.request.setShareCertificateUrl(certUrl);
            pair.request.setStatus("SHARES_ALLOTTED");
            if (pair.request.getAllotmentDeadlineDate() == null) {
                pair.request.setAllotmentDeadlineDate(LocalDate.now().plusDays(ALLOTMENT_STATUTORY_DAYS));
            }
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }

        CastingProject proj = projectRepo.findById(pair.projectId()).orElse(null);
        InvestmentDeal deal = pair.deal;
        if (deal == null && proj != null) {
            deal = createSynchronizedDeal(proj, company.getId(), pair.investorUserId(),
                    pair.request != null ? pair.request.getId() : null,
                    pair.request != null ? pair.request.getProposedTerms() : "");
        }
        if (deal != null) {
            deal.setPas3FilingUrl(pas3Url);
            deal.setShareCertificateUrl(certUrl);
            deal.setDealStage("FUNDED");
            if (deal.getCommittedAmount() == null || deal.getCommittedAmount().compareTo(BigDecimal.ZERO) <= 0) {
                BigDecimal confirmedSum = fetchMergedTransactions(pair).stream()
                        .filter(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus()) && t.getAmountPaid() != null)
                        .map(InvestmentTransaction::getAmountPaid)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (confirmedSum.compareTo(BigDecimal.ZERO) > 0) deal.setCommittedAmount(confirmedSum);
            }
            deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(deal);
        }
        recomputeProjectAmountRaised(proj);

        final Long refId = dealIdOrReqId(pair.request, deal);
        final String projTitle = proj != null ? proj.getProjectTitle() : "Project";
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Shares Allotted — Official Certificate Ready!",
                company.getCompanyName() + " filed PAS-3 and issued your Share Certificate for '" + projTitle
                        + "'. Download your Official Share Allotment Certificate in your Portfolio.",
                "SHARES_ALLOTTED",
                refId
        )));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("complianceStatus", "SHARES_ALLOTTED");
        out.put("status", "SHARES_ALLOTTED");
        out.put("pas3FilingUrl", pas3Url);
        out.put("shareCertificateUrl", certUrl);
        out.put("fundsWithdrawalLocked", false);
        return out;
    }

    @Transactional
    public Map<String, Object> withdrawOrRefundDeal(
            UserAccount actor,
            CastingCompany maybeCompany,
            Long dealOrReqId,
            Map<String, Object> body
    ) {
        boolean isCompany = maybeCompany != null;
        DealPair pair = isCompany
                ? resolveCompanyPair(maybeCompany.getId(), dealOrReqId)
                : resolveInvestorPair(actor.getId(), dealOrReqId);

        String action = nonBlank(str(body.get("action")), "WITHDRAW").toUpperCase(Locale.ROOT);
        String reason = truncate(nonBlank(str(body.get("reason")), "Due diligence / placement cancelled"), 500);
        String refundUtr = truncate(str(body.get("refundUtrNumber")), 100);

        if ("REFUND".equals(action)) {
            if (!isCompany) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the Casting Company can record a refund UTR.");
            }
            if (refundUtr.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Refund UTR number is required to mark a deal REFUNDED.");
            }
            List<InvestmentTransaction> txs = fetchMergedTransactions(pair);
            for (InvestmentTransaction tx : txs) {
                tx.setStatus("REFUNDED");
                tx.setRefundUtrNumber(refundUtr);
                tx.setRefundedAt(LocalDateTime.now());
                txRepo.save(tx);
            }
            if (pair.request != null) {
                pair.request.setStatus("REFUNDED");
                pair.request.setInvestorResponseNote(reason + " (Refund UTR: " + refundUtr + ")");
                pair.request.setUpdatedAt(LocalDateTime.now());
                requestRepo.save(pair.request);
            }
            if (pair.deal != null) {
                pair.deal.setDealStage("UNDER_REVIEW");
                pair.deal.setCommittedAmount(BigDecimal.ZERO);
                pair.deal.setWithdrawalReason(reason);
                pair.deal.setUpdatedAt(LocalDateTime.now());
                dealRepo.save(pair.deal);
            }
            CastingProject proj = projectRepo.findById(pair.projectId()).orElse(null);
            recomputeProjectAmountRaised(proj);

            userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                    inv,
                    "Escrow Refund Processed — UTR " + refundUtr,
                    maybeCompany.getCompanyName() + " processed your refund (UTR: " + refundUtr + ").",
                    "DEAL_REFUNDED",
                    dealIdOrReqId(pair.request, pair.deal)
            )));

            Map<String, Object> out = new LinkedHashMap<>();
            out.put("complianceStatus", "REFUNDED");
            out.put("status", "REFUNDED");
            out.put("refundUtrNumber", refundUtr);
            return out;
        }

        // WITHDRAW
        if (pair.request != null) {
            pair.request.setStatus("WITHDRAWN");
            pair.request.setInvestorResponseNote(reason);
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }
        if (pair.deal != null) {
            pair.deal.setWithdrawalReason(reason);
            pair.deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(pair.deal);
        }

        if (isCompany) {
            userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                    inv, "Deal Withdrawn", maybeCompany.getCompanyName() + " withdrew the deal: " + reason,
                    "DEAL_WITHDRAWN", dealIdOrReqId(pair.request, pair.deal)
            )));
        } else {
            notifyPairOwner(pair, "Investor Withdrew Interest",
                    (actor != null ? actor.getFullName() : "Investor") + " withdrew: " + reason,
                    "DEAL_WITHDRAWN", dealIdOrReqId(pair.request, pair.deal));
        }
        return Map.of("complianceStatus", "WITHDRAWN", "status", "WITHDRAWN", "reason", reason);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCompanyCapTable(CastingCompany company) {
        List<InvestmentDeal> deals = dealRepo.findByCastingCompanyIdOrderByUpdatedAtDescIdDesc(company.getId());
        Map<Long, CastingProject> projMap = new HashMap<>();
        projectRepo.findAll().forEach(p -> projMap.put(p.getId(), p));
        Map<Long, UserAccount> userMap = new HashMap<>();
        userAccountRepo.findAll().forEach(u -> userMap.put(u.getId(), u));

        List<Map<String, Object>> capRows = new ArrayList<>();
        BigDecimal totalAllottedCapital = BigDecimal.ZERO;
        BigDecimal totalConfirmedPendingAllotment = BigDecimal.ZERO;

        for (InvestmentDeal d : deals) {
            InvestmentRequest req = d.getInvestmentRequestId() != null ? requestRepo.findById(d.getInvestmentRequestId()).orElse(null) : null;
            List<InvestmentTransaction> txs = fetchMergedTransactions(new DealPair(req, d));
            String compStatus = computeLifecycleStatus(req, d, txs, List.of());
            boolean allotted = "SHARES_ALLOTTED".equals(compStatus) || "FUNDED".equalsIgnoreCase(d.getDealStage());
            boolean confirmed = "PAYMENT_CONFIRMED".equals(compStatus) || "COMMITTED".equalsIgnoreCase(d.getDealStage());
            if (!allotted && !confirmed) continue;

            BigDecimal amt = d.getCommittedAmount() != null ? d.getCommittedAmount() : BigDecimal.ZERO;
            if (allotted) totalAllottedCapital = totalAllottedCapital.add(amt);
            else totalConfirmedPendingAllotment = totalConfirmedPendingAllotment.add(amt);

            CastingProject p = projMap.get(d.getProjectId());
            UserAccount inv = userMap.get(d.getInvestorUserId());
            InvestorProfile ip = inv != null ? investorProfileRepo.findByUserAccountId(inv.getId()).orElse(null) : null;

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("dealId", d.getId());
            row.put("requestId", req != null ? req.getId() : null);
            row.put("projectId", d.getProjectId());
            row.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + d.getProjectId());
            row.put("investorName", ip != null ? nonBlank(ip.getInvestorName(), inv.getFullName()) : (inv != null ? inv.getFullName() : "Investor"));
            row.put("investorFirm", ip != null ? nonBlank(ip.getFirmName(), "") : "");
            row.put("panOrCin", ip != null ? nonBlank(ip.getPanOrCin(), "") : "");
            row.put("committedAmount", amt);
            row.put("equityOrSharePercent", d.getEquityOrSharePercent() != null ? d.getEquityOrSharePercent() : BigDecimal.ZERO);
            row.put("complianceStatus", compStatus);
            row.put("pas3FilingUrl", nonBlank(d.getPas3FilingUrl(), req != null ? nonBlank(req.getPas3FilingUrl(), "") : ""));
            row.put("shareCertificateUrl", nonBlank(d.getShareCertificateUrl(), req != null ? nonBlank(req.getShareCertificateUrl(), "") : ""));
            capRows.add(row);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("capTableEntries", capRows);
        out.put("totalAllottedCapital", totalAllottedCapital);
        out.put("totalConfirmedPendingAllotment", totalConfirmedPendingAllotment);
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getShareAllotmentCertificateSummary(UserAccount investorUser, Long dealOrReqId) {
        DealPair pair = resolveInvestorPair(investorUser.getId(), dealOrReqId);
        List<InvestmentTransaction> txs = fetchMergedTransactions(pair);
        String compStatus = computeLifecycleStatus(pair.request, pair.deal, txs, List.of());
        String certUrl = firstNonBlank(
                pair.deal != null ? pair.deal.getShareCertificateUrl() : null,
                pair.request != null ? pair.request.getShareCertificateUrl() : null
        );
        String pas3Url = firstNonBlank(
                pair.deal != null ? pair.deal.getPas3FilingUrl() : null,
                pair.request != null ? pair.request.getPas3FilingUrl() : null
        );
        if (!"SHARES_ALLOTTED".equals(compStatus) && certUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Official Share Allotment Certificate unlocks once the Casting Company uploads PAS-3 & Share Certificate.");
        }

        String companyName = resolveOwnerName(pair);
        String companyCity = resolveOwnerCity(pair);
        String projTitle = resolveProjectTitle(pair);
        InvestorProfile ip = investorProfileRepo.findByUserAccountId(investorUser.getId()).orElse(null);
        BigDecimal invested = pair.deal != null && pair.deal.getCommittedAmount() != null
                ? pair.deal.getCommittedAmount()
                : txs.stream().filter(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus())).map(InvestmentTransaction::getAmountPaid).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("certificateNumber", "EW-SEC42-" + (pair.deal != null ? pair.deal.getDealCode() : "REQ-" + pair.request.getId()));
        out.put("complianceStatus", compStatus);
        out.put("companyName", companyName);
        out.put("companyCity", companyCity);
        out.put("projectTitle", projTitle);
        out.put("investorName", ip != null ? nonBlank(ip.getInvestorName(), investorUser.getFullName()) : investorUser.getFullName());
        out.put("investorFirm", ip != null ? nonBlank(ip.getFirmName(), "") : "");
        out.put("panOrCin", ip != null ? nonBlank(ip.getPanOrCin(), "") : "");
        out.put("registeredBankAccountLast4", ip != null ? nonBlank(ip.getRegisteredBankAccountLast4(), "") : "");
        out.put("investedAmount", invested);
        out.put("equityOrSharePercent", pair.deal != null && pair.deal.getEquityOrSharePercent() != null ? pair.deal.getEquityOrSharePercent() : BigDecimal.ZERO);
        out.put("agreedTerms", pair.deal != null ? nonBlank(pair.deal.getAgreedTerms(), "") : (pair.request != null ? nonBlank(pair.request.getProposedTerms(), "") : ""));
        out.put("pas3FilingUrl", pas3Url);
        out.put("shareCertificateUrl", certUrl);
        out.put("utrReference", txs.isEmpty() ? "" : nonBlank(txs.get(0).getTransactionReferenceUtr(), ""));
        out.put("issuedAt", LocalDate.now().toString());
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInvestorTransactions(UserAccount investorUser) {
        Map<Long, CastingProject> projMap = new HashMap<>();
        projectRepo.findAll().forEach(p -> projMap.put(p.getId(), p));
        Map<Long, CastingCompany> compMap = new HashMap<>();
        companyRepo.findAll().forEach(c -> compMap.put(c.getId(), c));
        Map<Long, ProductionProject> pProjMap = new HashMap<>();
        if (prodProjectRepo != null) prodProjectRepo.findAll().forEach(pp -> pProjMap.put(pp.getId(), pp));
        Map<Long, ProductionHouse> phMap = new HashMap<>();
        if (phRepo != null) phRepo.findAll().forEach(ph -> phMap.put(ph.getId(), ph));
        Map<Long, InvestmentDeal> dealMap = new HashMap<>();
        dealRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(investorUser.getId()).forEach(d -> dealMap.put(d.getId(), d));

        List<Map<String, Object>> combined = new ArrayList<>();
        for (InvestmentTransaction t : txRepo.findByInvestorUserIdOrderByCreatedAtDescIdDesc(investorUser.getId())) {
            Map<String, Object> m = toTxMap(t);
            String pTitle;
            String cName;
            if (t.getProductionHouseId() != null) {
                ProductionProject pp = pProjMap.get(t.getProjectId());
                ProductionHouse ph = phMap.get(t.getProductionHouseId());
                pTitle = pp != null ? pp.getProjectTitle() : "Project #" + t.getProjectId();
                cName = ph != null ? ph.getCompanyName() : "Production House";
            } else {
                CastingProject p = projMap.get(t.getProjectId());
                CastingCompany c = t.getCastingCompanyId() != null ? compMap.get(t.getCastingCompanyId()) : null;
                pTitle = p != null ? p.getProjectTitle() : "Project #" + t.getProjectId();
                cName = c != null ? c.getCompanyName() : "Production House";
            }
            m.put("paymentChannel", "BANK_ESCROW");
            m.put("moduleType", "ESCROW_TRANSFER");
            m.put("projectTitle", pTitle);
            m.put("companyName", cName);
            combined.add(m);
        }

        for (RazorpayPaymentTransaction rzp : razorpayTxRepo.findByPayerUserIdOrderByIdDesc(investorUser.getId())) {
            if ("CREATED".equalsIgnoreCase(rzp.getStatus()) && !notBlank(rzp.getRazorpayPaymentId())) {
                continue;
            }
            Map<String, Object> meta = parseMetaJson(rzp.getMetadataJson());
            Long dealId = parseLong(meta.get("dealId"));
            Long projId = parseLong(meta.get("projectId"));
            if (dealId == null && ("INVESTOR_COMMITMENT".equalsIgnoreCase(rzp.getModuleType()) || "MOVIE_TRANCHE_RELEASE".equalsIgnoreCase(rzp.getModuleType()))) {
                dealId = rzp.getReferenceId();
            }
            InvestmentDeal d = dealId != null ? dealMap.get(dealId) : null;
            if (projId == null && d != null) projId = d.getProjectId();
            CastingProject p = projId != null ? projMap.get(projId) : null;
            CastingCompany c = d != null ? compMap.get(d.getCastingCompanyId())
                    : (p != null ? compMap.get(p.getCompanyId()) : null);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", "RZP-" + rzp.getId());
            m.put("razorpayTxId", rzp.getId());
            m.put("dealId", dealId);
            m.put("paymentChannel", "RAZORPAY");
            m.put("moduleType", nonBlank(rzp.getModuleType(), "RAZORPAY"));
            m.put("transactionReferenceUtr", nonBlank(rzp.getRazorpayPaymentId(), nonBlank(rzp.getRazorpayOrderId(), rzp.getInternalTxnRef())));
            m.put("razorpayOrderId", nonBlank(rzp.getRazorpayOrderId(), ""));
            m.put("remitterBankAccountLast4", "RZP");
            m.put("remitterIfsc", nonBlank(rzp.getModuleType(), "RAZORPAY"));
            m.put("amountPaid", rzp.getAmountInr());
            m.put("status", nonBlank(rzp.getStatus(), "PAID"));
            m.put("bankReceiptUrl", "/api/investor/transactions/razorpay/" + rzp.getId() + "/receipt");
            m.put("refundUtrNumber", "");
            m.put("projectTitle", p != null ? p.getProjectTitle() : humanizeModuleType(rzp.getModuleType()));
            m.put("companyName", c != null ? c.getCompanyName() : "Entertainment World (Razorpay)");
            LocalDateTime ts = rzp.getVerifiedAt() != null ? rzp.getVerifiedAt() : rzp.getCreatedAt();
            m.put("createdAt", ts != null ? ts.toString() : "");
            combined.add(m);
        }

        combined.sort((a, b) -> String.valueOf(b.getOrDefault("createdAt", ""))
                .compareTo(String.valueOf(a.getOrDefault("createdAt", ""))));
        return combined;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getRazorpayReceiptSummary(UserAccount investorUser, Long txId) {
        RazorpayPaymentTransaction rzp = razorpayTxRepo.findById(txId)
                .filter(t -> Objects.equals(t.getPayerUserId(), investorUser.getId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction receipt not found."));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("id", rzp.getId());
        out.put("internalTxnRef", nonBlank(rzp.getInternalTxnRef(), ""));
        out.put("razorpayOrderId", nonBlank(rzp.getRazorpayOrderId(), ""));
        out.put("razorpayPaymentId", nonBlank(rzp.getRazorpayPaymentId(), ""));
        out.put("moduleType", nonBlank(rzp.getModuleType(), ""));
        out.put("payerName", nonBlank(rzp.getPayerName(), investorUser.getFullName()));
        out.put("payerEmail", nonBlank(rzp.getPayerEmail(), investorUser.getEmail()));
        out.put("amountInr", rzp.getAmountInr());
        out.put("currency", nonBlank(rzp.getCurrency(), "INR"));
        out.put("status", nonBlank(rzp.getStatus(), "PAID"));
        out.put("receipt", nonBlank(rzp.getReceipt(), ""));
        LocalDateTime ts = rzp.getVerifiedAt() != null ? rzp.getVerifiedAt() : rzp.getCreatedAt();
        out.put("paidAt", ts != null ? ts.toString() : "");
        return out;
    }

    private Map<String, Object> parseMetaJson(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        try {
            return JSON.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private static String humanizeModuleType(String mt) {
        return switch (str(mt).toUpperCase(Locale.ROOT)) {
            case "INVESTOR_COMMITMENT" -> "Deal Commitment";
            case "MOVIE_TRANCHE_RELEASE" -> "Milestone Tranche Release";
            case "INVESTOR_SUBSCRIPTION" -> "Investor Plan Subscription";
            case "BRAND_PROMOTION" -> "Spotlight Brand Promotion";
            default -> nonBlank(mt, "Razorpay Payment").replace('_', ' ');
        };
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyEscrowTransactions(CastingCompany company) {
        if (company == null) return List.of();
        Map<Long, CastingProject> projMap = new HashMap<>();
        projectRepo.findByCompanyIdOrderByPostedDateDescIdDesc(company.getId()).forEach(p -> projMap.put(p.getId(), p));
        Map<Long, UserAccount> userMap = new HashMap<>();
        Map<Long, InvestorProfile> profMap = new HashMap<>();

        List<Map<String, Object>> out = new ArrayList<>();
        for (InvestmentTransaction t : txRepo.findByCastingCompanyIdOrderByCreatedAtDescIdDesc(company.getId())) {
            Map<String, Object> m = toTxMap(t);
            CastingProject p = t.getProjectId() != null ? projMap.get(t.getProjectId()) : null;
            if (p == null && t.getProjectId() != null) {
                p = projectRepo.findById(t.getProjectId()).orElse(null);
                if (p != null) projMap.put(p.getId(), p);
            }
            Long invId = t.getInvestorUserId();
            UserAccount invUser = invId != null
                    ? userMap.computeIfAbsent(invId, id -> userAccountRepo.findById(id).orElse(null))
                    : null;
            InvestorProfile invProf = invId != null
                    ? profMap.computeIfAbsent(invId, id -> investorProfileRepo.findByUserAccountId(id).orElse(null))
                    : null;
            m.put("projectTitle", p != null ? p.getProjectTitle() : ("Project #" + t.getProjectId()));
            m.put("investorName", invProf != null ? nonBlank(invProf.getInvestorName(), invUser != null ? invUser.getFullName() : "Investor")
                    : (invUser != null ? invUser.getFullName() : "Investor"));
            m.put("investorFirm", invProf != null ? nonBlank(invProf.getFirmName(), "") : "");
            m.put("dealOrReqId", t.getDealId() != null ? t.getDealId() : t.getRequestId());
            out.add(m);
        }
        return out;
    }

    // ==================== UNIFIED COMPLIANCE METADATA ENRICHMENT ====================

    public Map<String, Object> buildComplianceOverlay(InvestmentRequest req, InvestmentDeal deal) {
        DealPair pair = new DealPair(req, deal);
        List<InvestmentTransaction> txs = fetchMergedTransactions(pair);
        List<DealQaMessage> qas = fetchMergedQaMessagesRaw(pair);
        List<DealRoomAuditLog> audits = fetchMergedAuditLogsRaw(pair);

        String compStatus = computeLifecycleStatus(req, deal, txs, qas);
        int stepperStep = resolveStepperStep(compStatus, req, deal);
        LocalDate deadline = deal != null && deal.getAllotmentDeadlineDate() != null
                ? deal.getAllotmentDeadlineDate()
                : (req != null ? req.getAllotmentDeadlineDate() : null);
        long daysRem = deadline != null ? ChronoUnit.DAYS.between(LocalDate.now(), deadline) : -1L;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("complianceStatus", compStatus);
        out.put("stepperStep", stepperStep);
        out.put("pas4OfferLetterUrl", firstNonBlank(req != null ? req.getPas4OfferLetterUrl() : null, deal != null ? deal.getPas4OfferLetterUrl() : null));
        out.put("pas3FilingUrl", firstNonBlank(deal != null ? deal.getPas3FilingUrl() : null, req != null ? req.getPas3FilingUrl() : null));
        out.put("shareCertificateUrl", firstNonBlank(deal != null ? deal.getShareCertificateUrl() : null, req != null ? req.getShareCertificateUrl() : null));
        out.put("allotmentDeadlineDate", deadline != null ? deadline.toString() : "");
        out.put("allotmentDaysRemaining", daysRem);
        out.put("fundsWithdrawalLocked", "PAYMENT_CONFIRMED".equals(compStatus));
        out.put("proposedMeetingDate", deal != null ? nonBlank(deal.getProposedMeetingDate(), "") : "");
        out.put("proposedMeetingTime", deal != null ? nonBlank(deal.getProposedMeetingTime(), "") : "");
        out.put("proposedMeetingLink", deal != null ? nonBlank(deal.getProposedMeetingLink(), "") : "");
        out.put("proposedMeetingStatus", deal != null ? nonBlank(deal.getProposedMeetingStatus(), "") : "");
        out.put("withdrawalReason", deal != null ? nonBlank(deal.getWithdrawalReason(), "") : "");
        out.put("transactions", txs.stream().map(this::toTxMap).toList());
        out.put("razorpayPayments", findMatchingRazorpayPayments(pair));
        out.put("qaMessages", qas.stream().map(this::toQaMessageMap).toList());
        out.put("auditLogsCount", audits.size());
        return out;
    }

    public String computeLifecycleStatus(InvestmentRequest req, InvestmentDeal deal, List<InvestmentTransaction> txs, List<DealQaMessage> qas) {
        String reqSt = req != null ? str(req.getStatus()).toUpperCase(Locale.ROOT) : "";
        String dealSt = deal != null ? str(deal.getDealStage()).toUpperCase(Locale.ROOT) : "";
        if ("REFUNDED".equals(reqSt)) return "REFUNDED";
        if ("WITHDRAWN".equals(reqSt)) return "WITHDRAWN";
        if ("REJECTED".equals(reqSt) || "DECLINED".equals(reqSt)) return "REJECTED";
        if ("SHARES_ALLOTTED".equals(reqSt) || notBlank(firstNonBlank(deal != null ? deal.getShareCertificateUrl() : null, req != null ? req.getShareCertificateUrl() : null))) {
            return "SHARES_ALLOTTED";
        }
        if ("PAYMENT_CONFIRMED".equals(reqSt) || txs.stream().anyMatch(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus())) || "FUNDED".equals(dealSt) || "COMMITTED".equals(dealSt)) {
            return "PAYMENT_CONFIRMED";
        }
        if ("PAYMENT_SUBMITTED".equals(reqSt) || txs.stream().anyMatch(t -> "SUBMITTED".equalsIgnoreCase(t.getStatus()))) {
            return "PAYMENT_SUBMITTED";
        }
        if ("TERM_SHEET_ACCEPTED".equals(reqSt) || (deal != null && "SIGNED".equalsIgnoreCase(deal.getTermSheetStatus()))) {
            return "TERM_SHEET_ACCEPTED";
        }
        if ("TERM_SHEET_ISSUED".equals(reqSt) || (deal != null && "SENT".equalsIgnoreCase(deal.getTermSheetStatus())) || "TERM_SHEET".equals(dealSt)) {
            return "TERM_SHEET_ISSUED";
        }
        if ("MEETING_SCHEDULED".equals(reqSt) || (deal != null && notBlank(deal.getProposedMeetingDate()))) {
            return "MEETING_SCHEDULED";
        }
        if ("DEAL_ROOM_UNLOCKED".equals(reqSt) || "ACCEPTED".equals(reqSt) || "DUE_DILIGENCE".equals(dealSt)) {
            return "DEAL_ROOM_UNLOCKED";
        }
        if ("NDA_SIGNED".equals(reqSt) || "NDA_SIGNED".equals(dealSt) || (deal != null && deal.isNdaSigned())) {
            return "NDA_SIGNED";
        }
        if ("VIEWED".equals(reqSt) || "UNDER_REVIEW".equals(dealSt)) {
            return "VIEWED";
        }
        return "REQUEST_SENT";
    }

    public static int resolveStepperStep(String compStatus, InvestmentRequest req, InvestmentDeal deal) {
        return switch (str(compStatus).toUpperCase(Locale.ROOT)) {
            case "SHARES_ALLOTTED" -> 8;
            case "PAYMENT_CONFIRMED" -> 7;
            case "PAYMENT_SUBMITTED" -> 6;
            case "TERM_SHEET_ACCEPTED", "TERM_SHEET_ISSUED" -> 5;
            case "MEETING_SCHEDULED" -> 4;
            case "DEAL_ROOM_UNLOCKED" -> 3;
            case "NDA_SIGNED" -> 2;
            default -> 1;
        };
    }

    @Transactional
    public void syncRequestFromDealStage(InvestmentDeal deal, String targetRequestStatus) {
        if (deal == null || deal.getInvestmentRequestId() == null || !notBlank(targetRequestStatus)) return;
        requestRepo.findById(deal.getInvestmentRequestId()).ifPresent(r -> {
            if (!isAtOrBeyond(r.getStatus(), targetRequestStatus)) {
                r.setStatus(targetRequestStatus);
                r.setUpdatedAt(LocalDateTime.now());
                requestRepo.save(r);
            }
        });
    }

    // ==================== INTERNAL PAIR & MAPPING HELPERS ====================

    private record DealPair(InvestmentRequest request, InvestmentDeal deal) {
        Long companyId() { return request != null ? request.getCastingCompanyId() : deal.getCastingCompanyId(); }
        Long productionHouseId() { return request != null ? request.getProductionHouseId() : deal.getProductionHouseId(); }
        boolean isProductionHouse() { return productionHouseId() != null; }
        Long projectId() {
            if (request != null) return request.getProductionProjectId() != null ? request.getProductionProjectId() : request.getProjectId();
            return deal.getProductionProjectId() != null ? deal.getProductionProjectId() : deal.getProjectId();
        }
        Long investorUserId() { return request != null ? request.getInvestorUserId() : deal.getInvestorUserId(); }
    }

    private DealPair resolveProductionHousePair(Long phId, Long id) {
        Optional<InvestmentDeal> dOpt = dealRepo.findByIdAndProductionHouseId(id, phId);
        if (dOpt.isPresent()) {
            InvestmentDeal d = dOpt.get();
            InvestmentRequest r = d.getInvestmentRequestId() != null ? requestRepo.findById(d.getInvestmentRequestId()).orElse(null) : null;
            return new DealPair(r, d);
        }
        InvestmentRequest r = requestRepo.findByIdAndProductionHouseId(id, phId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal or Investment Request not found for your Production House."));
        Long ppId = r.getProductionProjectId() != null ? r.getProductionProjectId() : r.getProjectId();
        InvestmentDeal d = dealRepo.findByProductionProjectIdAndInvestorUserId(ppId, r.getInvestorUserId()).orElse(null);
        return new DealPair(r, d);
    }

    private String resolveProjectTitle(DealPair pair) {
        Long pid = pair.projectId();
        if (pair.isProductionHouse() && prodProjectRepo != null && pid != null) {
            return prodProjectRepo.findById(pid).map(ProductionProject::getProjectTitle).orElse("Project #" + pid);
        }
        return pid != null ? projectRepo.findById(pid).map(CastingProject::getProjectTitle).orElse("Project #" + pid) : "Project";
    }

    private String resolveOwnerName(DealPair pair) {
        if (pair.isProductionHouse() && phRepo != null) {
            return phRepo.findById(pair.productionHouseId()).map(ProductionHouse::getCompanyName).orElse("Production House");
        }
        return pair.companyId() != null ? companyRepo.findById(pair.companyId()).map(CastingCompany::getCompanyName).orElse("Production Studio") : "Production House";
    }

    private String resolveOwnerCity(DealPair pair) {
        if (pair.isProductionHouse() && phRepo != null) {
            return phRepo.findById(pair.productionHouseId()).map(ph -> nonBlank(ph.getCity(), "")).orElse("");
        }
        return pair.companyId() != null ? companyRepo.findById(pair.companyId()).map(c -> nonBlank(c.getCity(), "")).orElse("") : "";
    }

    private void notifyPairOwner(DealPair pair, String title, String message, String type, Long refId) {
        if (pair.isProductionHouse() && phRepo != null) {
            phRepo.findById(pair.productionHouseId()).ifPresent(ph -> notifyPhParties(ph, title, message, type, refId));
            return;
        }
        if (pair.companyId() != null) {
            companyRepo.findById(pair.companyId()).ifPresent(c -> notifyCompanyParties(c, title, message, type, refId));
        }
    }

    private void notifyPhParties(ProductionHouse ph, String title, String message, String type, Long refId) {
        if (ph == null) return;
        if (phNotifRepo != null) {
            Notification n = new Notification();
            n.setRecipientUserId(ph.getUserAccount() != null ? ph.getUserAccount().getId() : null);
            n.setProductionHouseId(ph.getId());
            n.setRecipientRole("PRODUCTION_HOUSE");
            n.setTitle(truncate(title, 175));
            n.setMessage(truncate(message, 990));
            n.setType(type);
            n.setReferenceId(refId);
            n.setCreatedAt(LocalDateTime.now());
            phNotifRepo.save(n);
        }
        if (ph.getUserAccount() != null) {
            vendorNotificationRepo.save(new VendorNotification(ph.getUserAccount(), truncate(title, 145), truncate(message, 490), type, refId));
        }
    }

    private Map<String, Object> toPitchProfileMapForPh(CastingPitchProfile cpp, ProductionHouse ph, ProductionProject proj) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", cpp.getId());
        m.put("productionHouseId", cpp.getProductionHouseId());
        m.put("companyName", ph != null ? ph.getCompanyName() : "Production House #" + cpp.getProductionHouseId());
        m.put("companyEmail", ph != null ? nonBlank(ph.getOfficialEmail(), "") : "");
        m.put("projectId", cpp.getProductionProjectId());
        m.put("projectTitle", proj != null ? proj.getProjectTitle() : "");
        m.put("financialYear", cpp.getFinancialYear());
        m.put("maxOffereesAllowed", cpp.getMaxOffereesAllowed());
        m.put("currentOffereesCount", cpp.getCurrentOffereesCount());
        m.put("remainingOfferees", Math.max(0, cpp.getMaxOffereesAllowed() - cpp.getCurrentOffereesCount()));
        m.put("adminApprovalStatus", nonBlank(cpp.getAdminApprovalStatus(), "PENDING_REVIEW"));
        m.put("incorporationCertificateUrl", nonBlank(cpp.getIncorporationCertificateUrl(), ""));
        m.put("registeredValuerReportUrl", nonBlank(cpp.getRegisteredValuerReportUrl(), ""));
        m.put("boardResolutionUrl", nonBlank(cpp.getBoardResolutionUrl(), ""));
        m.put("adminRemarks", nonBlank(cpp.getAdminRemarks(), ""));
        m.put("reviewedBy", nonBlank(cpp.getReviewedBy(), ""));
        m.put("reviewedAt", cpp.getReviewedAt() != null ? cpp.getReviewedAt().toString() : "");
        m.put("updatedAt", cpp.getUpdatedAt() != null ? cpp.getUpdatedAt().toString() : "");
        return m;
    }

    // ==================== PRODUCTION HOUSE DEAL ROOM COMPLIANCE METHODS ====================

    @Transactional
    public Map<String, Object> unlockDealRoomAndIssueOfferForPh(ProductionHouse ph, Long reqOrDealId, Map<String, Object> body) {
        if (!isProductionHousePitchAllowed(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Section 42 Pitch Profile certificates must be approved by Super Admin before unlocking a Deal Room.");
        }
        DealPair pair = resolveProductionHousePair(ph.getId(), reqOrDealId);
        InvestmentRequest req = pair.request;
        InvestmentDeal deal = pair.deal;
        Long ppId = pair.projectId();
        ProductionProject proj = (prodProjectRepo != null && ppId != null)
                ? prodProjectRepo.findById(ppId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production Project not found."))
                : null;
        if (proj == null || !"APPROVED".equalsIgnoreCase(proj.getFundraisingApprovalStatus()) || !proj.isOpenForInvestment()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Fundraising request must be approved by Super Admin before unlocking a Deal Room.");
        }
        CastingPitchProfile cpp = enforceAndRecordSection42OffereeForPh(ph.getId(), pair.investorUserId());
        if (deal == null) {
            InvestmentDeal d = new InvestmentDeal();
            d.setDealCode("DEAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            d.setProjectId(proj.getId());
            d.setProductionProjectId(proj.getId());
            d.setProductionHouseId(ph.getId());
            d.setInvestorUserId(pair.investorUserId());
            d.setInvestmentRequestId(req != null ? req.getId() : null);
            d.setDealStage("DUE_DILIGENCE");
            d.setPriorityLevel("NORMAL");
            d.setCommittedAmount(BigDecimal.ZERO);
            d.setAgreedTerms(truncate(nonBlank(req != null ? req.getProposedTerms() : null, proj.getExpectedReturns()), 1500));
            d.setCreatedAt(LocalDateTime.now());
            d.setUpdatedAt(LocalDateTime.now());
            deal = dealRepo.save(d);
        }
        String pas4Url = str(body.get("pas4OfferLetterUrl"));
        boolean issueFormalOffer = notBlank(pas4Url) || Boolean.TRUE.equals(body.get("issuePas4Offer"));
        String nextReqStatus = issueFormalOffer ? "TERM_SHEET_ISSUED" : "DEAL_ROOM_UNLOCKED";
        if (req != null) {
            if (!isAtOrBeyond(req.getStatus(), nextReqStatus)) req.setStatus(nextReqStatus);
            if (notBlank(pas4Url)) req.setPas4OfferLetterUrl(truncate(pas4Url, 500));
            req.setUpdatedAt(LocalDateTime.now());
            req = requestRepo.save(req);
        }
        if (notBlank(pas4Url)) deal.setPas4OfferLetterUrl(truncate(pas4Url, 500));
        if (!Set.of("COMMITTED", "FUNDED").contains(str(deal.getDealStage()).toUpperCase(Locale.ROOT))) {
            deal.setDealStage(issueFormalOffer ? "TERM_SHEET" : "DUE_DILIGENCE");
        }
        deal.setUpdatedAt(LocalDateTime.now());
        deal = dealRepo.save(deal);

        final Long notifRefId = dealIdOrReqId(req, deal);
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                issueFormalOffer ? "PAS-4 Offer Letter Issued: " + proj.getProjectTitle() : "Deal Room Unlocked: " + proj.getProjectTitle(),
                ph.getCompanyName() + (issueFormalOffer ? " issued a private placement PAS-4 offer & unlocked the Deal Room." : " approved your Deal Room access."),
                issueFormalOffer ? "PAS4_OFFER_ISSUED" : "DEAL_ROOM_UNLOCKED",
                notifRefId
        )));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", req != null ? req.getStatus() : nextReqStatus);
        out.put("requestId", req != null ? req.getId() : null);
        out.put("dealId", deal.getId());
        out.put("pas4OfferLetterUrl", nonBlank(req != null ? req.getPas4OfferLetterUrl() : deal.getPas4OfferLetterUrl(), ""));
        out.put("currentOffereesCount", cpp.getCurrentOffereesCount());
        out.put("maxOffereesAllowed", cpp.getMaxOffereesAllowed());
        out.put("financialYear", cpp.getFinancialYear());
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAuditLogsForPh(ProductionHouse ph, Long dealOrReqId) {
        return fetchMergedAuditLogs(resolveProductionHousePair(ph.getId(), dealOrReqId));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listQaMessagesForPh(ProductionHouse ph, Long dealOrReqId) {
        return fetchMergedQaMessages(resolveProductionHousePair(ph.getId(), dealOrReqId));
    }

    @Transactional
    public Map<String, Object> postQaOrScheduleCallForPh(ProductionHouse ph, Long dealOrReqId, Map<String, Object> body) {
        DealPair pair = resolveProductionHousePair(ph.getId(), dealOrReqId);
        String messageText = str(body.get("messageText"));
        String attachmentUrl = truncate(str(body.get("attachmentUrl")), 500);
        String meetingDate = truncate(str(body.get("meetingDate")), 32);
        String meetingTime = truncate(str(body.get("meetingTime")), 32);
        String meetingLink = truncate(str(body.get("meetingLink")), 500);
        boolean hasMeeting = notBlank(meetingDate) || notBlank(meetingLink);
        if (messageText.isBlank() && attachmentUrl.isBlank() && !hasMeeting) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a Q&A message, attachment, or pitch call slot details.");
        }
        if (hasMeeting && messageText.isBlank()) {
            messageText = "Proposed Pitch Call Slot: " + nonBlank(meetingDate, "TBD")
                    + (notBlank(meetingTime) ? " at " + meetingTime : "")
                    + (notBlank(meetingLink) ? " (" + meetingLink + ")" : "");
        }
        DealQaMessage msg = new DealQaMessage();
        msg.setRequestId(pair.request != null ? pair.request.getId() : null);
        msg.setDealId(pair.deal != null ? pair.deal.getId() : null);
        msg.setSenderRole("PRODUCTION_HOUSE");
        msg.setSenderId(ph.getId());
        msg.setSenderName(truncate(ph.getCompanyName(), 150));
        msg.setMessageText(messageText);
        msg.setAttachmentUrl(attachmentUrl);
        msg.setMeetingDate(meetingDate);
        msg.setMeetingTime(meetingTime);
        msg.setMeetingLink(meetingLink);
        msg.setCreatedAt(LocalDateTime.now());
        DealQaMessage saved = qaMessageRepo.save(msg);

        if (hasMeeting) {
            if (pair.deal != null) {
                pair.deal.setProposedMeetingDate(meetingDate);
                pair.deal.setProposedMeetingTime(meetingTime);
                pair.deal.setProposedMeetingLink(meetingLink);
                pair.deal.setProposedMeetingStatus(Boolean.TRUE.equals(body.get("confirmMeeting")) ? "CONFIRMED" : "PROPOSED");
                pair.deal.setUpdatedAt(LocalDateTime.now());
                dealRepo.save(pair.deal);
            }
            if (pair.request != null && !isAtOrBeyond(pair.request.getStatus(), "MEETING_SCHEDULED")) {
                pair.request.setStatus("MEETING_SCHEDULED");
                pair.request.setUpdatedAt(LocalDateTime.now());
                requestRepo.save(pair.request);
            }
        }
        String projTitle = resolveProjectTitle(pair);
        final String snippet = truncate(messageText, 180);
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                hasMeeting ? "Pitch Call Slot Updated: " + projTitle : "New Deal Room Q&A Message: " + projTitle,
                ph.getCompanyName() + ": " + snippet,
                hasMeeting ? "DEAL_MEETING_SCHEDULED" : "DEAL_QA_MESSAGE",
                dealIdOrReqId(pair.request, pair.deal)
        )));
        return toQaMessageMap(saved);
    }

    @Transactional
    public Map<String, Object> confirmFundsReceiptForPh(ProductionHouse ph, Long dealOrReqId, Map<String, Object> body) {
        DealPair pair = resolveProductionHousePair(ph.getId(), dealOrReqId);
        List<InvestmentTransaction> txs = fetchMergedTransactions(pair);
        InvestmentTransaction targetTx = txs.stream()
                .filter(t -> !"REFUNDED".equalsIgnoreCase(t.getStatus()) && !"REJECTED".equalsIgnoreCase(t.getStatus()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "No submitted escrow bank transfer found to confirm."));
        targetTx.setStatus("CONFIRMED");
        targetTx.setConfirmedAt(LocalDateTime.now());
        txRepo.save(targetTx);

        LocalDate deadline = LocalDate.now().plusDays(ALLOTMENT_STATUTORY_DAYS);
        if (pair.request != null) {
            pair.request.setStatus("PAYMENT_CONFIRMED");
            pair.request.setAllotmentDeadlineDate(deadline);
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }
        InvestmentDeal deal = pair.deal;
        if (deal != null) {
            BigDecimal confirmedSum = fetchMergedTransactions(pair).stream()
                    .filter(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus()) && t.getAmountPaid() != null)
                    .map(InvestmentTransaction::getAmountPaid)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            if (deal.getCommittedAmount() == null || deal.getCommittedAmount().compareTo(confirmedSum) < 0) {
                deal.setCommittedAmount(confirmedSum);
            }
            deal.setDealStage("COMMITTED");
            deal.setAllotmentDeadlineDate(deadline);
            deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(deal);
        }
        String projTitle = resolveProjectTitle(pair);
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Funds Confirmed — 60-Day Allotment Window Active",
                ph.getCompanyName() + " confirmed receipt of UTR " + targetTx.getTransactionReferenceUtr() + " for '" + projTitle + "'.",
                "PAYMENT_CONFIRMED",
                dealIdOrReqId(pair.request, deal)
        )));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("complianceStatus", "PAYMENT_CONFIRMED");
        out.put("status", "PAYMENT_CONFIRMED");
        out.put("allotmentDeadlineDate", deadline.toString());
        out.put("allotmentDaysRemaining", ChronoUnit.DAYS.between(LocalDate.now(), deadline));
        out.put("fundsWithdrawalLocked", true);
        out.put("confirmedTransaction", toTxMap(targetTx));
        return out;
    }

    @Transactional
    public Map<String, Object> uploadAllotmentProofForPh(ProductionHouse ph, Long dealOrReqId, Map<String, Object> body) {
        String pas3Url = truncate(str(body.get("pas3FilingUrl")), 500);
        String certUrl = truncate(str(body.get("shareCertificateUrl")), 500);
        if (pas3Url.isBlank() || certUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both PAS-3 ROC filing URL/file and Signed Share Certificate URL/file are required.");
        }
        DealPair pair = resolveProductionHousePair(ph.getId(), dealOrReqId);
        if (pair.request != null) {
            pair.request.setPas3FilingUrl(pas3Url);
            pair.request.setShareCertificateUrl(certUrl);
            pair.request.setStatus("SHARES_ALLOTTED");
            if (pair.request.getAllotmentDeadlineDate() == null) {
                pair.request.setAllotmentDeadlineDate(LocalDate.now().plusDays(ALLOTMENT_STATUTORY_DAYS));
            }
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }
        InvestmentDeal deal = pair.deal;
        if (deal != null) {
            deal.setPas3FilingUrl(pas3Url);
            deal.setShareCertificateUrl(certUrl);
            deal.setDealStage("FUNDED");
            if (deal.getCommittedAmount() == null || deal.getCommittedAmount().compareTo(BigDecimal.ZERO) <= 0) {
                BigDecimal confirmedSum = fetchMergedTransactions(pair).stream()
                        .filter(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus()) && t.getAmountPaid() != null)
                        .map(InvestmentTransaction::getAmountPaid)
                        .reduce(BigDecimal.ZERO, BigDecimal::add);
                if (confirmedSum.compareTo(BigDecimal.ZERO) > 0) deal.setCommittedAmount(confirmedSum);
            }
            deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(deal);
        }
        String projTitle = resolveProjectTitle(pair);
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Shares Allotted — Official Certificate Ready!",
                ph.getCompanyName() + " filed PAS-3 and issued your Share Certificate for '" + projTitle + "'.",
                "SHARES_ALLOTTED",
                dealIdOrReqId(pair.request, deal)
        )));
        return Map.of("complianceStatus", "SHARES_ALLOTTED", "status", "SHARES_ALLOTTED",
                "pas3FilingUrl", pas3Url, "shareCertificateUrl", certUrl, "fundsWithdrawalLocked", false);
    }

    @Transactional
    public Map<String, Object> withdrawOrRefundDealForPh(ProductionHouse ph, Long dealOrReqId, Map<String, Object> body) {
        DealPair pair = resolveProductionHousePair(ph.getId(), dealOrReqId);
        String action = nonBlank(str(body.get("action")), "WITHDRAW").toUpperCase(Locale.ROOT);
        String reason = truncate(nonBlank(str(body.get("reason")), "Due diligence / placement cancelled"), 500);
        String refundUtr = truncate(str(body.get("refundUtrNumber")), 100);
        if ("REFUND".equals(action)) {
            if (refundUtr.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Refund UTR number is required to mark a deal REFUNDED.");
            }
            for (InvestmentTransaction tx : fetchMergedTransactions(pair)) {
                tx.setStatus("REFUNDED");
                tx.setRefundUtrNumber(refundUtr);
                tx.setRefundedAt(LocalDateTime.now());
                txRepo.save(tx);
            }
            if (pair.request != null) {
                pair.request.setStatus("REFUNDED");
                pair.request.setInvestorResponseNote(reason + " (Refund UTR: " + refundUtr + ")");
                pair.request.setUpdatedAt(LocalDateTime.now());
                requestRepo.save(pair.request);
            }
            if (pair.deal != null) {
                pair.deal.setDealStage("UNDER_REVIEW");
                pair.deal.setCommittedAmount(BigDecimal.ZERO);
                pair.deal.setWithdrawalReason(reason);
                pair.deal.setUpdatedAt(LocalDateTime.now());
                dealRepo.save(pair.deal);
            }
            userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                    inv, "Escrow Refund Processed — UTR " + refundUtr,
                    ph.getCompanyName() + " processed your refund (UTR: " + refundUtr + ").",
                    "DEAL_REFUNDED", dealIdOrReqId(pair.request, pair.deal)
            )));
            return Map.of("complianceStatus", "REFUNDED", "status", "REFUNDED", "refundUtrNumber", refundUtr);
        }
        if (pair.request != null) {
            pair.request.setStatus("WITHDRAWN");
            pair.request.setInvestorResponseNote(reason);
            pair.request.setUpdatedAt(LocalDateTime.now());
            requestRepo.save(pair.request);
        }
        if (pair.deal != null) {
            pair.deal.setWithdrawalReason(reason);
            pair.deal.setUpdatedAt(LocalDateTime.now());
            dealRepo.save(pair.deal);
        }
        userAccountRepo.findById(pair.investorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv, "Deal Withdrawn", ph.getCompanyName() + " withdrew the deal: " + reason,
                "DEAL_WITHDRAWN", dealIdOrReqId(pair.request, pair.deal)
        )));
        return Map.of("complianceStatus", "WITHDRAWN", "status", "WITHDRAWN", "reason", reason);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPhCapTable(ProductionHouse ph) {
        List<InvestmentDeal> deals = dealRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(ph.getId());
        Map<Long, ProductionProject> projMap = new HashMap<>();
        if (prodProjectRepo != null) prodProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).forEach(p -> projMap.put(p.getId(), p));
        Map<Long, UserAccount> userMap = new HashMap<>();
        userAccountRepo.findAll().forEach(u -> userMap.put(u.getId(), u));
        List<Map<String, Object>> capRows = new ArrayList<>();
        BigDecimal totalAllottedCapital = BigDecimal.ZERO;
        BigDecimal totalConfirmedPendingAllotment = BigDecimal.ZERO;
        for (InvestmentDeal d : deals) {
            InvestmentRequest req = d.getInvestmentRequestId() != null ? requestRepo.findById(d.getInvestmentRequestId()).orElse(null) : null;
            List<InvestmentTransaction> txs = fetchMergedTransactions(new DealPair(req, d));
            String compStatus = computeLifecycleStatus(req, d, txs, List.of());
            boolean allotted = "SHARES_ALLOTTED".equals(compStatus) || "FUNDED".equalsIgnoreCase(d.getDealStage());
            boolean confirmed = "PAYMENT_CONFIRMED".equals(compStatus) || "COMMITTED".equalsIgnoreCase(d.getDealStage());
            if (!allotted && !confirmed) continue;
            BigDecimal amt = d.getCommittedAmount() != null ? d.getCommittedAmount() : BigDecimal.ZERO;
            if (allotted) totalAllottedCapital = totalAllottedCapital.add(amt);
            else totalConfirmedPendingAllotment = totalConfirmedPendingAllotment.add(amt);
            Long ppId = d.getProductionProjectId() != null ? d.getProductionProjectId() : d.getProjectId();
            ProductionProject p = projMap.get(ppId);
            UserAccount inv = userMap.get(d.getInvestorUserId());
            InvestorProfile ip = inv != null ? investorProfileRepo.findByUserAccountId(inv.getId()).orElse(null) : null;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("dealId", d.getId());
            row.put("requestId", req != null ? req.getId() : null);
            row.put("projectId", ppId);
            row.put("projectTitle", p != null ? p.getProjectTitle() : "Project #" + ppId);
            row.put("investorName", ip != null ? nonBlank(ip.getInvestorName(), inv != null ? inv.getFullName() : "Investor") : (inv != null ? inv.getFullName() : "Investor"));
            row.put("investorFirm", ip != null ? nonBlank(ip.getFirmName(), "") : "");
            row.put("panOrCin", ip != null ? nonBlank(ip.getPanOrCin(), "") : "");
            row.put("committedAmount", amt);
            row.put("equityOrSharePercent", d.getEquityOrSharePercent() != null ? d.getEquityOrSharePercent() : BigDecimal.ZERO);
            row.put("complianceStatus", compStatus);
            row.put("pas3FilingUrl", nonBlank(d.getPas3FilingUrl(), req != null ? nonBlank(req.getPas3FilingUrl(), "") : ""));
            row.put("shareCertificateUrl", nonBlank(d.getShareCertificateUrl(), req != null ? nonBlank(req.getShareCertificateUrl(), "") : ""));
            capRows.add(row);
        }
        return Map.of("capTableEntries", capRows, "totalAllottedCapital", totalAllottedCapital, "totalConfirmedPendingAllotment", totalConfirmedPendingAllotment);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPhEscrowTransactions(ProductionHouse ph) {
        Map<Long, ProductionProject> projMap = new HashMap<>();
        if (prodProjectRepo != null) prodProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).forEach(p -> projMap.put(p.getId(), p));
        List<Map<String, Object>> out = new ArrayList<>();
        for (InvestmentTransaction t : txRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId())) {
            Map<String, Object> m = toTxMap(t);
            ProductionProject p = t.getProjectId() != null ? projMap.get(t.getProjectId()) : null;
            UserAccount invUser = t.getInvestorUserId() != null ? userAccountRepo.findById(t.getInvestorUserId()).orElse(null) : null;
            InvestorProfile invProf = t.getInvestorUserId() != null ? investorProfileRepo.findByUserAccountId(t.getInvestorUserId()).orElse(null) : null;
            m.put("projectTitle", p != null ? p.getProjectTitle() : ("Project #" + t.getProjectId()));
            m.put("investorName", invProf != null ? nonBlank(invProf.getInvestorName(), invUser != null ? invUser.getFullName() : "Investor")
                    : (invUser != null ? invUser.getFullName() : "Investor"));
            m.put("investorFirm", invProf != null ? nonBlank(invProf.getFirmName(), "") : "");
            m.put("dealOrReqId", t.getDealId() != null ? t.getDealId() : t.getRequestId());
            out.add(m);
        }
        return out;
    }

    private DealPair resolveCompanyPair(Long companyId, Long id) {
        Optional<InvestmentDeal> dOpt = dealRepo.findByIdAndCastingCompanyId(id, companyId);
        if (dOpt.isPresent()) {
            InvestmentDeal d = dOpt.get();
            InvestmentRequest r = d.getInvestmentRequestId() != null ? requestRepo.findById(d.getInvestmentRequestId()).orElse(null) : null;
            return new DealPair(r, d);
        }
        InvestmentRequest r = requestRepo.findByIdAndCastingCompanyId(id, companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal or Investment Request not found for your company."));
        InvestmentDeal d = dealRepo.findByProjectIdAndInvestorUserId(r.getProjectId(), r.getInvestorUserId()).orElse(null);
        return new DealPair(r, d);
    }

    private DealPair resolveInvestorPair(Long investorUserId, Long id) {
        Optional<InvestmentDeal> dOpt = dealRepo.findByIdAndInvestorUserId(id, investorUserId);
        if (dOpt.isPresent()) {
            InvestmentDeal d = dOpt.get();
            InvestmentRequest r = d.getInvestmentRequestId() != null ? requestRepo.findById(d.getInvestmentRequestId()).orElse(null) : null;
            return new DealPair(r, d);
        }
        InvestmentRequest r = requestRepo.findByIdAndInvestorUserId(id, investorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal or Investment Request not found."));
        InvestmentDeal d = (r.getProductionHouseId() != null)
                ? dealRepo.findByProductionProjectIdAndInvestorUserId(
                        r.getProductionProjectId() != null ? r.getProductionProjectId() : r.getProjectId(), investorUserId).orElse(null)
                : dealRepo.findByProjectIdAndInvestorUserId(r.getProjectId(), investorUserId).orElse(null);
        return new DealPair(r, d);
    }

    private InvestmentDeal createSynchronizedDeal(CastingProject project, Long companyId, Long investorUserId, Long requestId, String terms) {
        InvestmentDeal d = new InvestmentDeal();
        d.setDealCode("DEAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        d.setProjectId(project.getId());
        d.setCastingCompanyId(companyId);
        d.setInvestorUserId(investorUserId);
        d.setInvestmentRequestId(requestId);
        d.setDealStage("DUE_DILIGENCE");
        d.setPriorityLevel("NORMAL");
        d.setCommittedAmount(BigDecimal.ZERO);
        d.setAgreedTerms(truncate(nonBlank(terms, project.getExpectedReturns()), 1500));
        d.setCreatedAt(LocalDateTime.now());
        d.setUpdatedAt(LocalDateTime.now());
        return dealRepo.save(d);
    }

    private List<InvestmentTransaction> fetchMergedTransactions(DealPair pair) {
        Map<Long, InvestmentTransaction> merged = new LinkedHashMap<>();
        if (pair.deal != null) {
            txRepo.findByDealIdOrderByCreatedAtDescIdDesc(pair.deal.getId()).forEach(t -> merged.put(t.getId(), t));
        }
        if (pair.request != null) {
            txRepo.findByRequestIdOrderByCreatedAtDescIdDesc(pair.request.getId()).forEach(t -> merged.put(t.getId(), t));
        }
        Long projId = pair.projectId();
        Long invId = pair.investorUserId();
        if (projId != null && invId != null) {
            for (InvestmentTransaction t : txRepo.findByInvestorUserIdOrderByCreatedAtDescIdDesc(invId)) {
                if (Objects.equals(projId, t.getProjectId())) {
                    merged.put(t.getId(), t);
                }
            }
        }
        return new ArrayList<>(merged.values());
    }

    private List<Map<String, Object>> findMatchingRazorpayPayments(DealPair pair) {
        Long invId = pair.investorUserId();
        Long projId = pair.projectId();
        Long dealId = pair.deal != null ? pair.deal.getId() : null;
        if (invId == null) return List.of();
        List<Map<String, Object>> out = new ArrayList<>();
        for (RazorpayPaymentTransaction rzp : razorpayTxRepo.findByPayerUserIdOrderByIdDesc(invId)) {
            if ("CREATED".equalsIgnoreCase(rzp.getStatus()) && !notBlank(rzp.getRazorpayPaymentId())) continue;
            String mt = str(rzp.getModuleType()).toUpperCase(Locale.ROOT);
            if (!"INVESTOR_COMMITMENT".equals(mt) && !"MOVIE_TRANCHE_RELEASE".equals(mt)) continue;
            Map<String, Object> meta = parseMetaJson(rzp.getMetadataJson());
            Long metaDealId = parseLong(meta.get("dealId"));
            if (metaDealId == null) metaDealId = rzp.getReferenceId();
            Long metaProjId = parseLong(meta.get("projectId"));
            boolean match = (dealId != null && Objects.equals(dealId, metaDealId))
                    || (projId != null && Objects.equals(projId, metaProjId));
            if (!match) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", rzp.getId());
            m.put("paymentId", nonBlank(rzp.getRazorpayPaymentId(), nonBlank(rzp.getRazorpayOrderId(), rzp.getInternalTxnRef())));
            m.put("orderId", nonBlank(rzp.getRazorpayOrderId(), ""));
            m.put("moduleType", humanizeModuleType(mt));
            m.put("amountInr", rzp.getAmountInr());
            m.put("status", nonBlank(rzp.getStatus(), "PAID"));
            LocalDateTime ts = rzp.getVerifiedAt() != null ? rzp.getVerifiedAt() : rzp.getCreatedAt();
            m.put("paidAt", ts != null ? ts.toString() : "");
            out.add(m);
        }
        return out;
    }

    private List<DealQaMessage> fetchMergedQaMessagesRaw(DealPair pair) {
        Map<Long, DealQaMessage> merged = new LinkedHashMap<>();
        if (pair.deal != null) {
            qaMessageRepo.findByDealIdOrderByCreatedAtAscIdAsc(pair.deal.getId()).forEach(m -> merged.put(m.getId(), m));
        }
        if (pair.request != null) {
            qaMessageRepo.findByRequestIdOrderByCreatedAtAscIdAsc(pair.request.getId()).forEach(m -> merged.put(m.getId(), m));
        }
        return merged.values().stream()
                .sorted(Comparator.comparing(m -> m.getCreatedAt() != null ? m.getCreatedAt() : LocalDateTime.MIN))
                .toList();
    }

    private List<DealRoomAuditLog> fetchMergedAuditLogsRaw(DealPair pair) {
        Map<Long, DealRoomAuditLog> merged = new LinkedHashMap<>();
        if (pair.deal != null) {
            auditLogRepo.findByDealIdOrderByCreatedAtDescIdDesc(pair.deal.getId()).forEach(a -> merged.put(a.getId(), a));
        }
        if (pair.request != null) {
            auditLogRepo.findByRequestIdOrderByCreatedAtDescIdDesc(pair.request.getId()).forEach(a -> merged.put(a.getId(), a));
        }
        return merged.values().stream()
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();
    }

    private List<Map<String, Object>> fetchMergedQaMessages(DealPair pair) {
        return fetchMergedQaMessagesRaw(pair).stream().map(this::toQaMessageMap).toList();
    }

    private List<Map<String, Object>> fetchMergedAuditLogs(DealPair pair) {
        return fetchMergedAuditLogsRaw(pair).stream().map(log -> {
            UserAccount inv = userAccountRepo.findById(log.getInvestorId()).orElse(null);
            InvestorProfile ip = inv != null ? investorProfileRepo.findByUserAccountId(inv.getId()).orElse(null) : null;
            return toAuditLogMap(log, ip, inv);
        }).toList();
    }

    private void recomputeProjectAmountRaised(CastingProject project) {
        if (project == null) return;
        List<InvestmentDeal> projDeals = dealRepo.findByProjectId(project.getId());
        BigDecimal committedSum = projDeals.stream()
                .filter(d -> Set.of("COMMITTED", "FUNDED").contains(str(d.getDealStage()).toUpperCase(Locale.ROOT)))
                .map(d -> d.getCommittedAmount() != null ? d.getCommittedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        project.setAmountRaised(committedSum);
        projectRepo.save(project);
    }

    private void notifyCompanyParties(CastingCompany company, String title, String message, String type, Long refId) {
        if (company == null) return;
        companyNotificationService.notifyCompany(company.getId(), company.getCompanyEmail(), title, message);
        if (company.getCompanyEmail() != null) {
            userAccountRepo.findByEmailAndRole(company.getCompanyEmail().toLowerCase(Locale.ROOT), UserRole.CASTING)
                    .ifPresent(u -> vendorNotificationRepo.save(new VendorNotification(u, title, message, type, refId)));
        }
    }

    private Map<String, Object> toPitchProfileMap(CastingPitchProfile cpp, CastingCompany company, CastingProject proj) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", cpp.getId());
        m.put("castingCompanyId", cpp.getCastingCompanyId());
        m.put("companyName", company != null ? company.getCompanyName() : "Studio #" + cpp.getCastingCompanyId());
        m.put("companyEmail", company != null ? nonBlank(company.getCompanyEmail(), "") : "");
        m.put("projectId", cpp.getProjectId());
        m.put("projectTitle", proj != null ? proj.getProjectTitle() : "");
        m.put("financialYear", cpp.getFinancialYear());
        m.put("maxOffereesAllowed", cpp.getMaxOffereesAllowed());
        m.put("currentOffereesCount", cpp.getCurrentOffereesCount());
        m.put("remainingOfferees", Math.max(0, cpp.getMaxOffereesAllowed() - cpp.getCurrentOffereesCount()));
        m.put("adminApprovalStatus", nonBlank(cpp.getAdminApprovalStatus(), "PENDING_REVIEW"));
        m.put("incorporationCertificateUrl", nonBlank(cpp.getIncorporationCertificateUrl(), ""));
        m.put("registeredValuerReportUrl", nonBlank(cpp.getRegisteredValuerReportUrl(), ""));
        m.put("boardResolutionUrl", nonBlank(cpp.getBoardResolutionUrl(), ""));
        m.put("adminRemarks", nonBlank(cpp.getAdminRemarks(), ""));
        m.put("reviewedBy", nonBlank(cpp.getReviewedBy(), ""));
        m.put("reviewedAt", cpp.getReviewedAt() != null ? cpp.getReviewedAt().toString() : "");
        m.put("updatedAt", cpp.getUpdatedAt() != null ? cpp.getUpdatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toTxMap(InvestmentTransaction t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("requestId", t.getRequestId());
        m.put("dealId", t.getDealId());
        m.put("investorUserId", t.getInvestorUserId());
        m.put("remitterBankAccountLast4", nonBlank(t.getRemitterBankAccountLast4(), ""));
        m.put("remitterIfsc", nonBlank(t.getRemitterIfsc(), ""));
        m.put("transactionReferenceUtr", nonBlank(t.getTransactionReferenceUtr(), ""));
        m.put("amountPaid", t.getAmountPaid());
        m.put("bankReceiptUrl", nonBlank(t.getBankReceiptUrl(), ""));
        m.put("status", t.getStatus());
        m.put("refundUtrNumber", nonBlank(t.getRefundUtrNumber(), ""));
        m.put("refundedAt", t.getRefundedAt() != null ? t.getRefundedAt().toString() : "");
        m.put("confirmedAt", t.getConfirmedAt() != null ? t.getConfirmedAt().toString() : "");
        m.put("createdAt", t.getCreatedAt() != null ? t.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toAuditLogMap(DealRoomAuditLog log, InvestorProfile profile, UserAccount inv) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", log.getId());
        m.put("requestId", log.getRequestId());
        m.put("dealId", log.getDealId());
        m.put("investorId", log.getInvestorId());
        m.put("investorName", profile != null ? nonBlank(profile.getInvestorName(), inv != null ? inv.getFullName() : "Investor")
                : (inv != null ? inv.getFullName() : "Investor #" + log.getInvestorId()));
        m.put("panOrCin", profile != null ? nonBlank(profile.getPanOrCin(), "") : "");
        m.put("documentId", nonBlank(log.getDocumentId(), ""));
        m.put("documentName", nonBlank(log.getDocumentName(), ""));
        m.put("actionType", log.getActionType());
        m.put("ipAddress", nonBlank(log.getIpAddress(), ""));
        m.put("userAgent", nonBlank(log.getUserAgent(), ""));
        m.put("createdAt", log.getCreatedAt() != null ? log.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toQaMessageMap(DealQaMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("requestId", msg.getRequestId());
        m.put("dealId", msg.getDealId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderId", msg.getSenderId());
        m.put("senderName", nonBlank(msg.getSenderName(), msg.getSenderRole()));
        m.put("messageText", nonBlank(msg.getMessageText(), ""));
        m.put("attachmentUrl", nonBlank(msg.getAttachmentUrl(), ""));
        m.put("meetingDate", nonBlank(msg.getMeetingDate(), ""));
        m.put("meetingTime", nonBlank(msg.getMeetingTime(), ""));
        m.put("meetingLink", nonBlank(msg.getMeetingLink(), ""));
        m.put("createdAt", msg.getCreatedAt() != null ? msg.getCreatedAt().toString() : "");
        return m;
    }

    private static String formatWatermark(InvestorProfile profile, UserAccount user, String ip, LocalDateTime at) {
        String name = profile != null ? nonBlank(profile.getInvestorName(), user.getFullName()) : user.getFullName();
        String id = profile != null ? nonBlank(profile.getPanOrCin(), "ID-" + user.getId()) : "ID-" + user.getId();
        return name + " | " + id + " | " + ip + " | " + (at != null ? at.toString().substring(0, Math.min(19, at.toString().length())).replace('T', ' ') : "");
    }

    private static String extractClientIp(HttpServletRequest req) {
        if (req == null) return "127.0.0.1";
        String xff = req.getHeader("X-Forwarded-For");
        if (xff != null && !xff.isBlank()) {
            return xff.split(",")[0].trim();
        }
        return nonBlank(req.getRemoteAddr(), "127.0.0.1");
    }

    private static Long dealIdOrReqId(InvestmentRequest r, InvestmentDeal d) {
        if (d != null && d.getId() != null) return d.getId();
        return r != null ? r.getId() : null;
    }

    private static boolean isAtOrBeyond(String currentStatus, String targetStatus) {
        return rankStatus(currentStatus) >= rankStatus(targetStatus);
    }

    private static int rankStatus(String status) {
        return switch (str(status).toUpperCase(Locale.ROOT)) {
            case "REFUNDED", "WITHDRAWN", "REJECTED", "DECLINED" -> 100;
            case "SHARES_ALLOTTED" -> 9;
            case "PAYMENT_CONFIRMED" -> 8;
            case "PAYMENT_SUBMITTED" -> 7;
            case "TERM_SHEET_ACCEPTED" -> 6;
            case "TERM_SHEET_ISSUED" -> 5;
            case "MEETING_SCHEDULED" -> 4;
            case "DEAL_ROOM_UNLOCKED", "ACCEPTED" -> 3;
            case "NDA_SIGNED" -> 2;
            case "VIEWED" -> 1;
            default -> 0;
        };
    }

    private List<Long> parseLongList(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) return List.of();
        try { return JSON.readValue(rawJson, LIST_LONG_TYPE); }
        catch (Exception ex) { return List.of(); }
    }

    private static String writeJson(Object obj) {
        try { return JSON.writeValueAsString(obj); }
        catch (Exception ex) { return "[]"; }
    }

    private static String digitsOnly(String v) {
        if (v == null) return "";
        String d = v.replaceAll("\\D", "");
        return d.length() > 4 ? d.substring(d.length() - 4) : d;
    }

    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fallback) { return notBlank(v) ? v : fallback; }
    private static String firstNonBlank(String a, String b) { return notBlank(a) ? a : nonBlank(b, ""); }
    private static String truncate(String v, int max) { return v == null || v.length() <= max ? v : v.substring(0, max); }
    private static Long parseLong(Object o) {
        try { return o == null || String.valueOf(o).isBlank() ? null : Long.valueOf(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return null; }
    }
    private static BigDecimal parseBigDecimal(Object o) {
        if (o == null) return null;
        String raw = String.valueOf(o).trim().replace(",", "");
        if (raw.isBlank()) return null;
        try { return new BigDecimal(raw); }
        catch (NumberFormatException ex) { return null; }
    }
}
