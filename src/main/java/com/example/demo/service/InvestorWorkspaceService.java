package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProjectApplication;
import in.sp.main.entity.ProjectBudgetItem;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.repository.ProjectApplicationRepository;
import in.sp.main.repository.ProjectBudgetItemRepository;
import in.sp.main.service.NotificationService;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
public class InvestorWorkspaceService {

    public static final int FREE_MONTHLY_REQUEST_LIMIT = 0;
    public static final List<String> VALID_MODELS = List.of("Equity", "Revenue Share", "Co-Production", "Debt");
    public static final List<String> DEAL_STAGES = List.of(
            "REQUEST_SENT", "UNDER_REVIEW", "NDA_SIGNED", "INTEREST_EXPRESSED",
            "DUE_DILIGENCE", "TERM_SHEET", "COMMITTED", "FUNDED"
    );
    private static final Set<String> FUNDED_STAGES = Set.of("COMMITTED", "FUNDED");
    private static final ObjectMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<List<Map<String, Object>>> LIST_MAP_TYPE = new TypeReference<>() {};
    private static final TypeReference<List<Long>> LIST_LONG_TYPE = new TypeReference<>() {};
    private static final Pattern PCT_PATTERN = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*%");

    private final InvestorProfileRepository investorProfileRepo;
    private final InvestmentRequestRepository requestRepo;
    private final InvestmentDealRepository dealRepo;
    private final InvestmentDealMessageRepository messageRepo;
    private final CastingProjectRepository projectRepo;
    private final CastingCompanyRepository companyRepo;
    private final UserAccountRepository userAccountRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final NotificationService companyNotificationService;
    private final PortalBridgeService portalBridgeService;
    private final FundraisingRequestRepository fundraisingRepo;
    private final ProjectBudgetItemRepository budgetItemRepo;
    private final InvestmentPayoutRepository payoutRepo;
    private final ProjectApplicationRepository projectAppRepo;
    private final PromotionCampaignRepository promoCampaignRepo;
    private final InfluencerPromotionRequestRepository promoReqRepo;
    private final FundraisingComplianceService complianceService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionHouseRepository phRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProductionProjectRepository prodProjectRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private NotificationRepository phNotifRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private SubscriptionPlanRepository subscriptionPlanRepository;

    public InvestorWorkspaceService(
            InvestorProfileRepository investorProfileRepo,
            InvestmentRequestRepository requestRepo,
            InvestmentDealRepository dealRepo,
            InvestmentDealMessageRepository messageRepo,
            CastingProjectRepository projectRepo,
            CastingCompanyRepository companyRepo,
            UserAccountRepository userAccountRepo,
            VendorNotificationRepository vendorNotificationRepo,
            NotificationService companyNotificationService,
            PortalBridgeService portalBridgeService,
            FundraisingRequestRepository fundraisingRepo,
            ProjectBudgetItemRepository budgetItemRepo,
            InvestmentPayoutRepository payoutRepo,
            ProjectApplicationRepository projectAppRepo,
            PromotionCampaignRepository promoCampaignRepo,
            InfluencerPromotionRequestRepository promoReqRepo,
            FundraisingComplianceService complianceService
    ) {
        this.investorProfileRepo = investorProfileRepo;
        this.requestRepo = requestRepo;
        this.dealRepo = dealRepo;
        this.messageRepo = messageRepo;
        this.projectRepo = projectRepo;
        this.companyRepo = companyRepo;
        this.userAccountRepo = userAccountRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.companyNotificationService = companyNotificationService;
        this.portalBridgeService = portalBridgeService;
        this.fundraisingRepo = fundraisingRepo;
        this.budgetItemRepo = budgetItemRepo;
        this.payoutRepo = payoutRepo;
        this.projectAppRepo = projectAppRepo;
        this.promoCampaignRepo = promoCampaignRepo;
        this.promoReqRepo = promoReqRepo;
        this.complianceService = complianceService;
    }

    // ==================== INVESTOR DASHBOARD & PROFILE ====================

    @Transactional
    public Map<String, Object> getInvestorDashboard(UserAccount investorUser) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        boolean dirty = resetMonthlyQuotaIfDue(profile);
        String effectiveTier = refreshAndGetEffectiveTier(profile);
        boolean verifiedNow = profile.isVerified()
                || (investorUser.getVerificationStatus() == VerificationStatus.APPROVED && !investorUser.isSuspended())
                || !"FREE".equals(effectiveTier);
        if (verifiedNow != profile.isVerified()) {
            profile.setVerified(verifiedNow);
            dirty = true;
        }
        if (profile.isPromoted() && profile.getPromotionExpiryDate() != null
                && profile.getPromotionExpiryDate().isBefore(LocalDateTime.now())) {
            profile.setPromoted(false);
            dirty = true;
        }
        if (dirty) {
            profile.setUpdatedAt(LocalDateTime.now());
            profile = investorProfileRepo.save(profile);
        }

        List<Map<String, Object>> requests = listInvestorRequests(investorUser);
        List<Map<String, Object>> marketplace = listOpenProjects(investorUser, null, null, null, null, null, null);
        List<Map<String, Object>> deals = listInvestorDeals(investorUser);
        List<VendorNotification> notifs = vendorNotificationRepo.findByRecipientOrderByCreatedAtDesc(investorUser);

        List<InvestmentDeal> rawDeals = dealRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(investorUser.getId());
        BigDecimal totalCommitted = rawDeals.stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null)
                .map(InvestmentDeal::getCommittedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        long incomingCount = requestRepo.findByInvestorUserIdOrderByIdDesc(investorUser.getId()).stream()
                .filter(r -> !"INVESTOR_TO_COMPANY".equalsIgnoreCase(r.getDirection()))
                .count();
        long outgoingCount = requestRepo.findByInvestorUserIdOrderByIdDesc(investorUser.getId()).stream()
                .filter(r -> "INVESTOR_TO_COMPANY".equalsIgnoreCase(r.getDirection()))
                .count();

        Map<String, Object> kpis = new LinkedHashMap<>();
        kpis.put("directRequestsReceived", incomingCount);
        kpis.put("outgoingRequestsSent", outgoingCount);
        kpis.put("openProjectsAvailable", marketplace.size());
        kpis.put("activeDeals", deals.size());
        kpis.put("totalCommittedCapital", totalCommitted);

        Map<String, Object> subscriptionSummary = buildSubscriptionSummary(profile);
        Map<String, Object> analytics = buildPortfolioAnalytics(effectiveTier, rawDeals, marketplace);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("kpis", kpis);
        out.put("profile", toProfileMap(profile, investorUser));
        out.put("subscription", subscriptionSummary);
        out.put("analytics", analytics);
        out.put("teamMembers", "ENTERPRISE".equals(effectiveTier) ? parseTeamMembers(profile.getTeamMembersJson()) : List.of());
        out.put("requests", requests);
        out.put("marketplace", marketplace);
        out.put("deals", deals);
        out.put("payouts", listInvestorPayouts(investorUser));
        out.put("notifications", notifs.stream().map(this::toNotifMap).toList());
        out.put("unreadNotifications", notifs.stream().filter(n -> !n.isReadFlag()).count());
        return out;
    }

    @Transactional
    public Map<String, Object> getProfile(UserAccount investorUser) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        return toProfileMap(profile, investorUser);
    }

    @Transactional
    public Map<String, Object> updateProfile(UserAccount investorUser, Map<String, Object> body) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);

        String invName = str(body.get("investorName"));
        if (!invName.isBlank()) {
            profile.setInvestorName(truncate(invName, 150));
            investorUser.setFullName(truncate(invName, 120));
        }
        if (body.containsKey("firmName")) {
            String firm = truncate(str(body.get("firmName")), 150);
            profile.setFirmName(firm);
            investorUser.setOrganizationName(firm.isBlank() ? investorUser.getFullName() : firm);
        }
        BigDecimal minT = parseBigDecimal(body.get("minTicketSize"));
        BigDecimal maxT = parseBigDecimal(body.get("maxTicketSize"));
        if (minT != null) profile.setMinTicketSize(minT.max(BigDecimal.ZERO));
        if (maxT != null) profile.setMaxTicketSize(maxT.max(BigDecimal.ZERO));
        if (profile.getMaxTicketSize() != null && profile.getMinTicketSize() != null
                && profile.getMaxTicketSize().compareTo(BigDecimal.ZERO) > 0
                && profile.getMinTicketSize().compareTo(profile.getMaxTicketSize()) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum ticket size cannot exceed maximum ticket size.");
        }

        if (body.containsKey("preferredGenres")) {
            Object rawGenres = body.get("preferredGenres");
            if (rawGenres instanceof Collection<?> col) {
                profile.setPreferredGenres(col.stream().map(String::valueOf).map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.joining(", ")));
            } else {
                profile.setPreferredGenres(truncate(str(rawGenres), 600));
            }
        }
        if (body.containsKey("investmentModel")) {
            String model = str(body.get("investmentModel"));
            if (!model.isBlank()) {
                String canonical = VALID_MODELS.stream().filter(m -> m.equalsIgnoreCase(model)).findFirst()
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported investment model: " + model));
                profile.setInvestmentModel(canonical);
                investorUser.setProfessionalCategory(canonical);
            }
        }
        if (body.containsKey("bio")) {
            String bio = truncate(str(body.get("bio")), 2000);
            profile.setBio(bio);
            investorUser.setPortfolioOrBio(truncate(bio, 500));
        }
        if (body.containsKey("city")) {
            String city = truncate(str(body.get("city")), 80);
            profile.setCity(city);
            investorUser.setCity(city);
        }
        if (body.containsKey("websiteUrl")) {
            profile.setWebsiteUrl(truncate(str(body.get("websiteUrl")), 255));
        }
        boolean kycDetailsChanged = false;
        if (body.containsKey("panOrCin")) {
            String pan = truncate(str(body.get("panOrCin")).toUpperCase(Locale.ROOT), 40);
            if (!pan.equals(str(profile.getPanOrCin()))) kycDetailsChanged = true;
            profile.setPanOrCin(pan);
        }
        if (body.containsKey("investorType")) {
            String invType = truncate(str(body.get("investorType")).toUpperCase(Locale.ROOT), 60);
            if (!invType.equals(str(profile.getInvestorType()))) kycDetailsChanged = true;
            profile.setInvestorType(invType);
        }
        if (body.containsKey("registeredBankName")) {
            String bankName = truncate(str(body.get("registeredBankName")), 150);
            if (!bankName.equals(str(profile.getRegisteredBankName()))) kycDetailsChanged = true;
            profile.setRegisteredBankName(bankName);
        }
        if (body.containsKey("registeredBankAccountLast4")) {
            String digits = str(body.get("registeredBankAccountLast4")).replaceAll("\\D", "");
            String last4 = digits.length() > 4 ? digits.substring(digits.length() - 4) : digits;
            if (!last4.isBlank() && last4.length() != 4) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registered bank account last 4 digits must be exactly 4 digits.");
            }
            if (!last4.equals(str(profile.getRegisteredBankAccountLast4()))) kycDetailsChanged = true;
            profile.setRegisteredBankAccountLast4(last4);
        }
        if (body.containsKey("registeredBankIfsc")) {
            String ifsc = truncate(str(body.get("registeredBankIfsc")).toUpperCase(Locale.ROOT), 20);
            if (!ifsc.equals(str(profile.getRegisteredBankIfsc()))) kycDetailsChanged = true;
            profile.setRegisteredBankIfsc(ifsc);
        }
        if (kycDetailsChanged) {
            profile.setKycStatus("PENDING_REVIEW");
        }
        String effTier = refreshAndGetEffectiveTier(profile);
        profile.setVerified(profile.isVerified()
                || (investorUser.getVerificationStatus() == VerificationStatus.APPROVED && !investorUser.isSuspended())
                || !"FREE".equals(effTier));
        profile.setUpdatedAt(LocalDateTime.now());

        userAccountRepo.save(investorUser);
        InvestorProfile saved = investorProfileRepo.save(profile);
        return toProfileMap(saved, investorUser);
    }

    // ==================== DIRECT REQUESTS INBOX ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInvestorRequests(UserAccount investorUser) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String tier = refreshAndGetEffectiveTier(profile);
        List<InvestmentRequest> rows = requestRepo.findByInvestorUserIdOrderByIdDesc(investorUser.getId());
        List<Map<String, Object>> enriched = enrichRequests(rows);
        if ("FREE".equals(tier)) {
            enriched.forEach(this::redactLockedInvestorItem);
        }
        return enriched;
    }

    @Transactional
    public Map<String, Object> respondToRequest(UserAccount investorUser, Long requestId, String actionRaw, String note) {
        requirePaidInvestorPass(investorUser, "Take a subscription pass inside your dashboard to respond to investment requests.");
        InvestmentRequest req = requestRepo.findByIdAndInvestorUserId(requestId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investment request not found."));
        String action = str(actionRaw).toUpperCase(Locale.ROOT);
        InvestorProfile invProfile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String invDisplay = nonBlank(invProfile.getFirmName(), invProfile.getInvestorName());

        if (req.getProductionHouseId() != null && phRepo != null && prodProjectRepo != null) {
            ProductionProject pp = prodProjectRepo.findById(req.getProductionProjectId() != null ? req.getProductionProjectId() : req.getProjectId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Linked production project not found."));
            ProductionHouse ph = phRepo.findById(req.getProductionHouseId()).orElse(null);
            req.setInvestorResponseNote(truncate(str(note), 1500));
            req.setUpdatedAt(LocalDateTime.now());
            InvestmentDeal deal = null;
            switch (action) {
                case "ACCEPT", "ACCEPT_OPEN_DEAL_ROOM" -> {
                    if (ph == null || !complianceService.isProductionHousePitchAllowed(ph.getId())
                            || !"APPROVED".equalsIgnoreCase(pp.getFundraisingApprovalStatus())) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "Both Section 42 Pitch Profile certificates and Fundraising Request must be approved by Super Admin before accepting investment deals.");
                    }
                    req.setStatus("ACCEPTED");
                    deal = dealRepo.findByProductionProjectIdAndInvestorUserId(pp.getId(), investorUser.getId())
                            .orElseGet(() -> {
                                InvestmentDeal nd = new InvestmentDeal();
                                nd.setDealCode("DEAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                                nd.setProjectId(pp.getId());
                                nd.setProductionProjectId(pp.getId());
                                nd.setProductionHouseId(ph.getId());
                                nd.setInvestorUserId(investorUser.getId());
                                nd.setInvestmentRequestId(req.getId());
                                nd.setDealStage("DUE_DILIGENCE");
                                nd.setCommittedAmount(BigDecimal.ZERO);
                                nd.setAgreedTerms(truncate(nonBlank(req.getProposedTerms(), pp.getExpectedReturns()), 1500));
                                nd.setNotes(truncate(str(note), 2000));
                                nd.setCreatedAt(LocalDateTime.now());
                                nd.setUpdatedAt(LocalDateTime.now());
                                return nd;
                            });
                    if ("INTEREST_EXPRESSED".equalsIgnoreCase(deal.getDealStage())) deal.setDealStage("DUE_DILIGENCE");
                    if (deal.getInvestmentRequestId() == null) deal.setInvestmentRequestId(req.getId());
                    if (notBlank(note)) deal.setNotes(truncate(note, 2000));
                    deal.setUpdatedAt(LocalDateTime.now());
                    deal = dealRepo.save(deal);
                    if (notBlank(note)) saveDealMessageInternal(deal, investorUser.getId(), invDisplay, "Investor", note);
                    notifyPhParties(ph, "Investment Pitch Accepted",
                            invDisplay + " accepted your pitch for '" + pp.getProjectTitle() + "' and opened a Deal Room.",
                            "INVESTMENT_REQUEST_ACCEPTED", deal.getId());
                }
                case "REQUEST_INFO", "MORE_INFO", "MORE_INFO_REQUESTED" -> {
                    req.setStatus("MORE_INFO_REQUESTED");
                    notifyPhParties(ph, "More Information Requested",
                            invDisplay + " requested additional details for '" + pp.getProjectTitle() + "'." + (notBlank(note) ? " Note: " + note : ""),
                            "INVESTMENT_REQUEST_INFO", req.getId());
                }
                case "DECLINE" -> {
                    req.setStatus("DECLINED");
                    notifyPhParties(ph, "Investment Pitch Declined",
                            invDisplay + " declined the investment request for '" + pp.getProjectTitle() + "'." + (notBlank(note) ? " Note: " + note : ""),
                            "INVESTMENT_REQUEST_DECLINED", req.getId());
                }
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + actionRaw);
            }
            requestRepo.save(req);
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("request", enrichRequests(List.of(req)).get(0));
            if (deal != null) out.put("deal", enrichDeals(List.of(deal)).get(0));
            return out;
        }

        CastingProject project = projectRepo.findById(req.getProjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Linked project not found."));
        CastingCompany company = companyRepo.findById(req.getCastingCompanyId()).orElse(null);

        req.setInvestorResponseNote(truncate(str(note), 1500));
        req.setUpdatedAt(LocalDateTime.now());

        InvestmentDeal deal = null;
        switch (action) {
            case "ACCEPT", "ACCEPT_OPEN_DEAL_ROOM" -> {
                if (!complianceService.isMarketplacePitchAllowed(company.getId())
                        || !"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus())) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Both Section 42 Pitch Profile certificates and Fundraising Request must be approved by Super Admin before accepting investment deals.");
                }
                req.setStatus("ACCEPTED");
                deal = dealRepo.findByProjectIdAndInvestorUserId(project.getId(), investorUser.getId())
                        .orElseGet(() -> createNewDeal(project, req.getCastingCompanyId(), investorUser.getId(), req.getId(),
                                "INTEREST_EXPRESSED", BigDecimal.ZERO, req.getProposedTerms(), note));
                if ("INTEREST_EXPRESSED".equalsIgnoreCase(deal.getDealStage())) {
                    deal.setDealStage("DUE_DILIGENCE");
                }
                if (deal.getInvestmentRequestId() == null) deal.setInvestmentRequestId(req.getId());
                if (notBlank(note)) deal.setNotes(truncate(note, 2000));
                deal.setUpdatedAt(LocalDateTime.now());
                deal = dealRepo.save(deal);

                if (notBlank(note)) {
                    saveDealMessageInternal(deal, investorUser.getId(), invDisplay, "Investor", note);
                }
                notifyCompanyParties(company, "Investment Pitch Accepted",
                        invDisplay + " accepted your pitch for '" + project.getProjectTitle() + "' and opened a Deal Room.",
                        "INVESTMENT_REQUEST_ACCEPTED", deal.getId());
            }
            case "REQUEST_INFO", "MORE_INFO", "MORE_INFO_REQUESTED" -> {
                req.setStatus("MORE_INFO_REQUESTED");
                notifyCompanyParties(company, "More Information Requested",
                        invDisplay + " requested additional details for '" + project.getProjectTitle() + "'."
                                + (notBlank(note) ? " Note: " + note : ""),
                        "INVESTMENT_REQUEST_INFO", req.getId());
            }
            case "DECLINE" -> {
                req.setStatus("DECLINED");
                notifyCompanyParties(company, "Investment Pitch Declined",
                        invDisplay + " declined the investment request for '" + project.getProjectTitle() + "'."
                                + (notBlank(note) ? " Note: " + note : ""),
                        "INVESTMENT_REQUEST_DECLINED", req.getId());
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + actionRaw);
        }

        requestRepo.save(req);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("request", enrichRequests(List.of(req)).get(0));
        if (deal != null) {
            out.put("deal", enrichDeals(List.of(deal)).get(0));
        }
        return out;
    }

    // ==================== LIVE PROJECT MARKETPLACE ====================

    @Transactional
    public List<Map<String, Object>> listOpenProjects(String q, String genre, BigDecimal minTicket, BigDecimal maxTicket, String productionStage) {
        return listOpenProjects(null, q, genre, minTicket, maxTicket, productionStage, null);
    }

    @Transactional
    public List<Map<String, Object>> listOpenProjects(
            UserAccount viewerUser,
            String q,
            String genre,
            BigDecimal minTicket,
            BigDecimal maxTicket,
            String productionStage,
            BigDecimal minRoi
    ) {
        InvestorProfile viewerProfile = viewerUser != null ? portalBridgeService.ensureInvestorProfileForUser(viewerUser) : null;
        String viewerTier = viewerProfile != null ? refreshAndGetEffectiveTier(viewerProfile) : "FREE";
        if (minRoi != null && minRoi.compareTo(BigDecimal.ZERO) > 0 && "FREE".equals(viewerTier)) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Advanced ROI filtering requires PRO or ENTERPRISE subscription. Upgrade via Razorpay.");
        }

        if (prodProjectRepo == null || phRepo == null) {
            return List.of();
        }
        Map<Long, ProductionHouse> activePhs = phRepo.findAll().stream()
                .filter(ph -> !ph.isSuspended() && "APPROVED".equalsIgnoreCase(ph.getVerificationStatus()))
                .collect(Collectors.toMap(ProductionHouse::getId, Function.identity()));

        String qF = str(q).toLowerCase(Locale.ROOT);
        String gF = str(genre).toLowerCase(Locale.ROOT);
        String sF = str(productionStage).toLowerCase(Locale.ROOT);

        return prodProjectRepo.findByFundraisingApprovalStatusIgnoreCaseAndOpenForInvestmentTrueOrderByUpdatedAtDescIdDesc("APPROVED").stream()
                .filter(p -> p.getProductionHouse() != null && activePhs.containsKey(p.getProductionHouse().getId()))
                .filter(p -> complianceService.isProductionHousePitchAllowed(p.getProductionHouse().getId()))
                .filter(p -> {
                    ProductionHouse ph = activePhs.get(p.getProductionHouse().getId());
                    if (!qF.isBlank()) {
                        String hay = String.join(" ",
                                nonBlank(p.getProjectTitle(), ""),
                                nonBlank(p.getLogline(), ""),
                                nonBlank(p.getProjectDetails(), ""),
                                nonBlank(p.getProjectLanguage(), ""),
                                ph.getCompanyName()
                        ).toLowerCase(Locale.ROOT);
                        if (!hay.contains(qF)) return false;
                    }
                    if (!gF.isBlank()) {
                        String genreHay = String.join(" ",
                                nonBlank(p.getProjectType(), ""),
                                nonBlank(p.getGenre(), ""),
                                nonBlank(p.getLogline(), ""),
                                nonBlank(p.getProjectDetails(), "")
                        ).toLowerCase(Locale.ROOT);
                        if (!genreHay.contains(gF)) return false;
                    }
                    if (!sF.isBlank()) {
                        String st = nonBlank(p.getProductionStage(), "").toLowerCase(Locale.ROOT);
                        if (!st.contains(sF)) return false;
                    }
                    BigDecimal goal = p.getFundingGoal() != null ? p.getFundingGoal() : BigDecimal.ZERO;
                    if (minTicket != null && goal.compareTo(BigDecimal.ZERO) > 0 && goal.compareTo(minTicket) < 0) return false;
                    if (maxTicket != null && maxTicket.compareTo(BigDecimal.ZERO) > 0 && goal.compareTo(maxTicket) > 0) return false;
                    if (minRoi != null && minRoi.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal roi = extractRoiPercent(nonBlank(p.getExpectedReturns(), p.getProposedTerms()));
                        if (roi == null || roi.compareTo(minRoi) < 0) return false;
                    }
                    return true;
                })
                .sorted((a, b) -> Boolean.compare(b.isPromotedForInvestors(), a.isPromotedForInvestors()))
                .map(p -> toMarketplaceProductionProjectMap(p, activePhs.get(p.getProductionHouse().getId()), viewerProfile))
                .toList();
    }

    @Transactional
    public Map<String, Object> expressInterestOrCommit(UserAccount investorUser, Long projectId, Map<String, Object> body) {
        if (prodProjectRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project repository unavailable.");
        }
        ProductionProject project = prodProjectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production House project not found."));
        ProductionHouse ph = project.getProductionHouse();
        if (ph == null || ph.isSuspended() || !"APPROVED".equalsIgnoreCase(ph.getVerificationStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This Production House is not approved for fundraising.");
        }
        if (!project.isOpenForInvestment() || !"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This project is not approved and open for investment.");
        }
        if (!complianceService.isProductionHousePitchAllowed(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This Production House's Section 42 compliance certificates are pending Super Admin approval.");
        }

        InvestorProfile invProfile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        resetMonthlyQuotaIfDue(invProfile);
        String tier = refreshAndGetEffectiveTier(invProfile);
        String priorityLevel = resolvePriorityLevel(tier);
        if ("FREE".equals(tier)) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Take a PRO or ENTERPRISE subscription pass inside your dashboard to send investment requests or inspect deals.");
        }

        Optional<InvestmentDeal> existingOpt = dealRepo.findByProductionProjectIdAndInvestorUserId(projectId, investorUser.getId());
        boolean isNewOutgoing = existingOpt.isEmpty();
        if (isNewOutgoing) {
            int monthlyLimit = resolveInvestorMonthlyRequestLimit(tier);
            if (monthlyLimit >= 0 && invProfile.getMonthlyRequestsUsed() >= monthlyLimit) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                        "Monthly investment request limit reached (" + invProfile.getMonthlyRequestsUsed() + "/" + monthlyLimit + ") on your " + tier + " plan.");
            }
        }

        String rawStage = str(body.get("dealStage")).toUpperCase(Locale.ROOT);
        boolean commitFunds = Boolean.TRUE.equals(body.get("commitFunds")) || isFundedStage(rawStage);
        BigDecimal parsedCommit = parseBigDecimal(body.get("committedAmount"));
        if (parsedCommit == null) parsedCommit = parseBigDecimal(body.get("askAmount"));
        final BigDecimal commitAmount = (parsedCommit == null || parsedCommit.compareTo(BigDecimal.ZERO) < 0)
                ? BigDecimal.ZERO : parsedCommit;
        if (commitFunds && commitAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Committed amount must be greater than zero.");
        }

        String terms = str(body.get("agreedTerms"));
        String notes = str(body.get("notes"));
        String targetStage = commitFunds
                ? ("FUNDED".equals(rawStage) ? "FUNDED" : "COMMITTED")
                : (DEAL_STAGES.contains(rawStage) ? rawStage : "REQUEST_SENT");

        InvestmentRequest outgoingReq = null;
        if (isNewOutgoing) {
            invProfile.setMonthlyRequestsUsed(invProfile.getMonthlyRequestsUsed() + 1);
            invProfile.setUpdatedAt(LocalDateTime.now());
            investorProfileRepo.save(invProfile);

            BigDecimal askAmt = commitAmount.compareTo(BigDecimal.ZERO) > 0
                    ? commitAmount
                    : (project.getFundingGoal() != null ? project.getFundingGoal() : BigDecimal.ONE);
            InvestmentRequest r = new InvestmentRequest();
            r.setRequestCode("OUT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            r.setProjectId(project.getId());
            r.setProductionProjectId(project.getId());
            r.setProductionHouseId(ph.getId());
            r.setInvestorUserId(investorUser.getId());
            r.setAskAmount(askAmt);
            r.setProposedTerms(truncate(notBlank(terms) ? terms : nonBlank(project.getProposedTerms(), "Standard Terms"), 1500));
            r.setPitchMessage(truncate(notBlank(notes) ? notes : "Funding request initiated from Investor Dashboard", 3000));
            r.setStatus("PENDING");
            r.setPriorityLevel(priorityLevel);
            r.setDirection("INVESTOR_TO_COMPANY");
            r.setCreatedAt(LocalDateTime.now());
            r.setUpdatedAt(LocalDateTime.now());
            outgoingReq = requestRepo.save(r);
        }

        final Long linkedReqId = outgoingReq != null ? outgoingReq.getId() : null;
        InvestmentDeal deal = existingOpt.orElseGet(() -> {
            InvestmentDeal d = new InvestmentDeal();
            d.setDealCode("DEAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
            d.setProjectId(project.getId());
            d.setProductionProjectId(project.getId());
            d.setProductionHouseId(ph.getId());
            d.setInvestorUserId(investorUser.getId());
            d.setInvestmentRequestId(linkedReqId);
            d.setDealStage(targetStage);
            d.setCommittedAmount(commitAmount);
            d.setAgreedTerms(truncate(notBlank(terms) ? terms : nonBlank(project.getProposedTerms(), ""), 1500));
            d.setNotes(truncate(str(notes), 2000));
            d.setCreatedAt(LocalDateTime.now());
            d.setUpdatedAt(LocalDateTime.now());
            return d;
        });
        deal.setPriorityLevel(priorityLevel);
        if (linkedReqId != null && deal.getInvestmentRequestId() == null) deal.setInvestmentRequestId(linkedReqId);
        if (commitFunds) {
            deal.setDealStage("FUNDED".equals(rawStage) ? "FUNDED" : "COMMITTED");
            BigDecimal updatedCommit = Boolean.TRUE.equals(body.get("incrementCommitment")) && existingOpt.isPresent()
                    ? (deal.getCommittedAmount() != null ? deal.getCommittedAmount() : BigDecimal.ZERO).add(commitAmount)
                    : commitAmount;
            deal.setCommittedAmount(updatedCommit);
            if (deal.getTranchesJson() == null || deal.getTranchesJson().isBlank()) {
                deal.setTranchesJson(buildDefaultTranchesJson(updatedCommit));
            }
        }
        if (!terms.isBlank()) deal.setAgreedTerms(truncate(terms, 1500));
        if (!notes.isBlank()) deal.setNotes(truncate(notes, 2000));
        if (hasSignedNda(invProfile, projectId)) {
            deal.setNdaSigned(true);
            if (deal.getNdaSignedAt() == null) deal.setNdaSignedAt(LocalDateTime.now());
        }
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);

        String invDisplay = nonBlank(invProfile.getFirmName(), invProfile.getInvestorName());
        if (!notes.isBlank()) {
            saveDealMessageInternal(saved, investorUser.getId(), invDisplay, "Investor", notes);
        }
        recomputePhProjectAmountRaised(projectId);

        String title = commitFunds ? "New Capital Commitment Received" : "Investor Funding Request";
        String msg = commitFunds
                ? invDisplay + " (" + tier + ") committed ₹" + commitAmount.toPlainString() + " to '" + project.getProjectTitle() + "'."
                : invDisplay + " (" + tier + " Investor) sent a funding request for '" + project.getProjectTitle() + "'.";
        notifyPhParties(ph, title, msg, "INVESTMENT_DEAL_UPDATE", saved.getId());

        return enrichDeals(List.of(saved)).get(0);
    }

    // ==================== ACTIVE DEALS & DEAL ROOM ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInvestorDeals(UserAccount investorUser) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String tier = refreshAndGetEffectiveTier(profile);
        List<Map<String, Object>> enriched = enrichDeals(dealRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(investorUser.getId()));
        if ("FREE".equals(tier)) {
            enriched.forEach(this::redactLockedInvestorItem);
        }
        return enriched;
    }

    @Transactional
    public Map<String, Object> updateDealStage(UserAccount investorUser, Long dealId, Map<String, Object> body) {
        requirePaidInvestorPass(investorUser, "Take a subscription pass inside your dashboard to manage deals or send requests.");
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));

        String requestedStage = str(body.get("dealStage")).toUpperCase(Locale.ROOT);
        if (!DEAL_STAGES.contains(requestedStage)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid dealStage. Allowed: " + DEAL_STAGES);
        }

        BigDecimal amt = parseBigDecimal(body.get("committedAmount"));
        if (amt != null) {
            if (amt.compareTo(BigDecimal.ZERO) < 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Committed amount cannot be negative.");
            }
            if (Boolean.TRUE.equals(body.get("incrementCommitment"))) {
                BigDecimal current = deal.getCommittedAmount() != null ? deal.getCommittedAmount() : BigDecimal.ZERO;
                deal.setCommittedAmount(current.add(amt));
            } else {
                deal.setCommittedAmount(amt);
            }
        }
        if (isFundedStage(requestedStage)
                && (deal.getCommittedAmount() == null || deal.getCommittedAmount().compareTo(BigDecimal.ZERO) <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a positive committed amount before marking deal as Funded / Committed.");
        }

        InvestorProfile invProfile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String tier = refreshAndGetEffectiveTier(invProfile);
        if ("NDA_SIGNED".equals(requestedStage)) {
            if ("FREE".equals(tier)) {
                throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED, "PRO or ENTERPRISE subscription is required for NDA signing.");
            }
            deal.setNdaSigned(true);
            if (deal.getNdaSignedAt() == null) deal.setNdaSignedAt(LocalDateTime.now());
            addSignedNdaProject(invProfile, deal.getProductionProjectId() != null ? deal.getProductionProjectId() : deal.getProjectId());
            investorProfileRepo.save(invProfile);
        }
        if (isFundedStage(requestedStage) && (deal.getTranchesJson() == null || deal.getTranchesJson().isBlank())) {
            deal.setTranchesJson(buildDefaultTranchesJson(deal.getCommittedAmount()));
        }

        deal.setDealStage(requestedStage);
        if (body.containsKey("agreedTerms")) deal.setAgreedTerms(truncate(str(body.get("agreedTerms")), 1500));
        if (body.containsKey("notes")) deal.setNotes(truncate(str(body.get("notes")), 2000));
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);

        if (saved.getProductionProjectId() != null) {
            recomputePhProjectAmountRaised(saved.getProductionProjectId());
        } else if (saved.getProjectId() != null) {
            recomputeProjectAmountRaised(saved.getProjectId());
        }

        String invDisplay = nonBlank(invProfile.getFirmName(), invProfile.getInvestorName());
        if (saved.getProductionHouseId() != null && phRepo != null) {
            ProductionHouse ph = phRepo.findById(saved.getProductionHouseId()).orElse(null);
            ProductionProject pProj = (saved.getProductionProjectId() != null && prodProjectRepo != null)
                    ? prodProjectRepo.findById(saved.getProductionProjectId()).orElse(null) : null;
            String projName = pProj != null ? pProj.getProjectTitle() : "Project #" + saved.getProductionProjectId();
            notifyPhParties(ph, "Deal Stage Updated: " + requestedStage.replace("_", " "),
                    invDisplay + " moved '" + projName + "' to " + requestedStage.replace("_", " ")
                            + (isFundedStage(requestedStage) ? " (Committed ₹" + saved.getCommittedAmount().toPlainString() + ")" : ""),
                    "INVESTMENT_DEAL_STAGE", saved.getId());
        } else if (saved.getProjectId() != null) {
            CastingProject project = projectRepo.findById(saved.getProjectId()).orElse(null);
            CastingCompany company = saved.getCastingCompanyId() != null
                    ? companyRepo.findById(saved.getCastingCompanyId()).orElse(null) : null;
            String projName = project != null ? project.getProjectTitle() : "Project #" + saved.getProjectId();
            notifyCompanyParties(company, "Deal Stage Updated: " + requestedStage.replace("_", " "),
                    invDisplay + " moved '" + projName + "' to " + requestedStage.replace("_", " ")
                            + (isFundedStage(requestedStage) ? " (Committed ₹" + saved.getCommittedAmount().toPlainString() + ")" : ""),
                    "INVESTMENT_DEAL_STAGE", saved.getId());
        }

        return enrichDeals(List.of(saved)).get(0);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDealMessagesForInvestor(UserAccount investorUser, Long dealId) {
        dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        return listDealMessagesRaw(dealId);
    }

    @Transactional
    public Map<String, Object> postDealMessageAsInvestor(UserAccount investorUser, Long dealId, String textRaw) {
        InvestorProfile invProfile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if ("FREE".equals(refreshAndGetEffectiveTier(invProfile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Direct Deal Room messaging is unlocked on PRO and ENTERPRISE plans. Upgrade via Razorpay.");
        }
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        String text = str(textRaw);
        if (text.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty.");

        String senderDisplay = nonBlank(invProfile.getFirmName(), invProfile.getInvestorName());
        InvestmentDealMessage saved = saveDealMessageInternal(deal, investorUser.getId(), senderDisplay, "Investor", text);

        CastingCompany company = companyRepo.findById(deal.getCastingCompanyId()).orElse(null);
        notifyCompanyParties(company, "New Deal Room Note",
                senderDisplay + ": " + truncate(text, 140),
                "DEAL_ROOM_MESSAGE", deal.getId());

        return toMessageMap(saved);
    }

    // ==================== CASTING COMPANY -> INVESTOR FLOWS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> browseInvestors(String q, String genre, String investmentModel, BigDecimal minTicket, BigDecimal maxTicket) {
        String qF = str(q).toLowerCase(Locale.ROOT);
        String gF = str(genre).toLowerCase(Locale.ROOT);
        String mF = str(investmentModel).toLowerCase(Locale.ROOT);

        return userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.INVESTOR)).stream()
                .filter(u -> !u.isSuspended() && u.getVerificationStatus() != VerificationStatus.REJECTED)
                .map(u -> {
                    InvestorProfile p = portalBridgeService.ensureInvestorProfileForUser(u);
                    Map<String, Object> m = toProfileMap(p, u);
                    m.put("investorUserId", u.getId());
                    return m;
                })
                .filter(m -> {
                    if (!qF.isBlank()) {
                        String hay = (m.get("investorName") + " " + m.get("firmName") + " " + m.get("city") + " " + m.get("bio") + " " + m.get("preferredGenres")).toLowerCase(Locale.ROOT);
                        if (!hay.contains(qF)) return false;
                    }
                    if (!gF.isBlank()) {
                        if (!String.valueOf(m.get("preferredGenres")).toLowerCase(Locale.ROOT).contains(gF)) return false;
                    }
                    if (!mF.isBlank()) {
                        if (!String.valueOf(m.get("investmentModel")).toLowerCase(Locale.ROOT).contains(mF)) return false;
                    }
                    BigDecimal pMin = (BigDecimal) m.get("minTicketSize");
                    BigDecimal pMax = (BigDecimal) m.get("maxTicketSize");
                    if (minTicket != null && pMax != null && pMax.compareTo(BigDecimal.ZERO) > 0 && pMax.compareTo(minTicket) < 0) return false;
                    if (maxTicket != null && maxTicket.compareTo(BigDecimal.ZERO) > 0 && pMin != null && pMin.compareTo(maxTicket) > 0) return false;
                    return true;
                })
                .sorted((a, b) -> {
                    boolean aPromo = Boolean.TRUE.equals(a.get("isPromoted"));
                    boolean bPromo = Boolean.TRUE.equals(b.get("isPromoted"));
                    if (aPromo != bPromo) return aPromo ? -1 : 1;
                    int tierCmp = Integer.compare(
                            tierWeight(String.valueOf(b.getOrDefault("subscriptionTier", "FREE"))),
                            tierWeight(String.valueOf(a.getOrDefault("subscriptionTier", "FREE")))
                    );
                    if (tierCmp != 0) return tierCmp;
                    long idA = parseLong(a.get("userId")) != null ? parseLong(a.get("userId")) : 0L;
                    long idB = parseLong(b.get("userId")) != null ? parseLong(b.get("userId")) : 0L;
                    return Long.compare(idB, idA);
                })
                .toList();
    }

    @Transactional
    public Map<String, Object> sendDirectPitch(CastingCompany company, Map<String, Object> body) {
        Long projectId = parseLong(body.get("projectId"));
        Long investorUserId = parseLong(body.get("investorUserId"));
        BigDecimal askAmount = parseBigDecimal(body.get("askAmount"));
        String proposedTerms = str(body.get("proposedTerms"));
        String pitchMessage = str(body.get("pitchMessage"));

        if (projectId == null || investorUserId == null || askAmount == null || askAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid projectId, investorUserId, and positive askAmount are required.");
        }
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your casting company."));
        if (!complianceService.isMarketplacePitchAllowed(company.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Section 42 Pitch Profile certificates (Incorporation Certificate, Registered Valuer Report, Board Resolution) must be approved by Super Admin before sending requests to investors.");
        }
        if (!"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus()) || !project.isOpenForInvestment()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Fundraising request must be approved by Admin before pitching investors for this project.");
        }
        UserAccount investor = userAccountRepo.findById(investorUserId)
                .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target investor account not found."));

        InvestmentRequest req = new InvestmentRequest();
        req.setRequestCode("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        req.setProjectId(project.getId());
        req.setCastingCompanyId(company.getId());
        req.setInvestorUserId(investor.getId());
        req.setAskAmount(askAmount);
        req.setProposedTerms(truncate(proposedTerms, 1500));
        req.setPitchMessage(truncate(pitchMessage, 3000));
        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        InvestmentRequest saved = requestRepo.save(req);

        VendorNotification invNotif = new VendorNotification(
                investor,
                "New Investment Pitch: " + project.getProjectTitle(),
                company.getCompanyName() + " sent you a direct pitch requesting ₹" + askAmount.toPlainString() + ".",
                "COMPANY_PITCH",
                saved.getId()
        );
        vendorNotificationRepo.save(invNotif);

        companyNotificationService.notifyCompany(
                company.getId(),
                company.getCompanyEmail(),
                "Investment Request Sent",
                "Sent pitch for '" + project.getProjectTitle() + "' to " + investor.getFullName() + "."
        );

        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyRequests(CastingCompany company) {
        List<InvestmentRequest> sorted = requestRepo.findByCastingCompanyIdOrderByIdDesc(company.getId()).stream()
                .sorted((a, b) -> {
                    int pCmp = Integer.compare(priorityWeight(b.getPriorityLevel()), priorityWeight(a.getPriorityLevel()));
                    return pCmp != 0 ? pCmp : Long.compare(b.getId(), a.getId());
                })
                .toList();
        return enrichRequests(sorted);
    }

    @Transactional
    public Map<String, Object> respondToCompanyIncomingRequest(CastingCompany company, Long requestId, String actionRaw, String note) {
        InvestmentRequest req = requestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investment request not found for your company."));
        String action = str(actionRaw).toUpperCase(Locale.ROOT);
        CastingProject project = projectRepo.findById(req.getProjectId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Linked project not found."));
        UserAccount investorUser = userAccountRepo.findById(req.getInvestorUserId()).orElse(null);

        req.setInvestorResponseNote(truncate(str(note), 1500));
        req.setUpdatedAt(LocalDateTime.now());

        InvestmentDeal deal = null;
        switch (action) {
            case "ACCEPT", "ACCEPT_OPEN_DEAL_ROOM" -> {
                if (!complianceService.isMarketplacePitchAllowed(company.getId())
                        || !"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus())) {
                    throw new ResponseStatusException(
                            HttpStatus.CONFLICT,
                            "Both Section 42 Pitch Profile certificates and Fundraising Request must be approved by Super Admin before accepting investment deals.");
                }
                req.setStatus("ACCEPTED");
                deal = dealRepo.findByProjectIdAndInvestorUserId(project.getId(), req.getInvestorUserId())
                        .orElseGet(() -> createNewDeal(project, company.getId(), req.getInvestorUserId(), req.getId(),
                                "DUE_DILIGENCE", BigDecimal.ZERO, req.getProposedTerms(), note));
                if (Set.of("REQUEST_SENT", "UNDER_REVIEW", "INTEREST_EXPRESSED").contains(str(deal.getDealStage()).toUpperCase(Locale.ROOT))) {
                    deal.setDealStage("DUE_DILIGENCE");
                }
                if (deal.getInvestmentRequestId() == null) deal.setInvestmentRequestId(req.getId());
                if (notBlank(note)) deal.setNotes(truncate(note, 2000));
                deal.setUpdatedAt(LocalDateTime.now());
                deal = dealRepo.save(deal);

                if (notBlank(note)) {
                    saveDealMessageInternal(deal, null, company.getCompanyName(), "Casting Company", note);
                }
                if (investorUser != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            investorUser,
                            "Funding Request Accepted: " + project.getProjectTitle(),
                            company.getCompanyName() + " accepted your funding request and moved '" + project.getProjectTitle() + "' to Due Diligence.",
                            "COMPANY_REQUEST_ACCEPTED",
                            deal.getId()
                    ));
                }
            }
            case "REQUEST_INFO", "MORE_INFO", "MORE_INFO_REQUESTED" -> {
                req.setStatus("MORE_INFO_REQUESTED");
                if (investorUser != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            investorUser,
                            "Studio Requested More Details: " + project.getProjectTitle(),
                            company.getCompanyName() + " requested additional info on your funding request." + (notBlank(note) ? " Note: " + note : ""),
                            "COMPANY_REQUEST_INFO",
                            req.getId()
                    ));
                }
            }
            case "DECLINE" -> {
                req.setStatus("DECLINED");
                if (investorUser != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            investorUser,
                            "Funding Request Declined: " + project.getProjectTitle(),
                            company.getCompanyName() + " declined the funding request." + (notBlank(note) ? " Note: " + note : ""),
                            "COMPANY_REQUEST_DECLINED",
                            req.getId()
                    ));
                }
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + actionRaw);
        }

        requestRepo.save(req);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("request", enrichRequests(List.of(req)).get(0));
        if (deal != null) {
            out.put("deal", enrichDeals(List.of(deal)).get(0));
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyDeals(CastingCompany company) {
        return enrichDeals(dealRepo.findByCastingCompanyIdOrderByUpdatedAtDescIdDesc(company.getId()));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDealMessagesForCompany(CastingCompany company, Long dealId) {
        dealRepo.findByIdAndCastingCompanyId(dealId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found for your company."));
        return listDealMessagesRaw(dealId);
    }

    @Transactional
    public Map<String, Object> postDealMessageAsCompany(CastingCompany company, Long dealId, String textRaw) {
        InvestmentDeal deal = dealRepo.findByIdAndCastingCompanyId(dealId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found for your company."));
        String text = str(textRaw);
        if (text.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message cannot be empty.");

        UserAccount companyUser = userAccountRepo.findByEmailAndRole(company.getCompanyEmail().toLowerCase(Locale.ROOT), UserRole.CASTING).orElse(null);
        InvestmentDealMessage saved = saveDealMessageInternal(deal, companyUser != null ? companyUser.getId() : null,
                company.getCompanyName(), "Casting Company", text);

        userAccountRepo.findById(deal.getInvestorUserId()).ifPresent(inv -> {
            VendorNotification vn = new VendorNotification(
                    inv,
                    "Deal Room Message: " + company.getCompanyName(),
                    truncate(text, 160),
                    "DEAL_ROOM_MESSAGE",
                    deal.getId()
            );
            vendorNotificationRepo.save(vn);
        });

        return toMessageMap(saved);
    }

    @Transactional
    public void notifyInvestorsOfOpenProject(CastingProject project, CastingCompany company) {
        if (project == null || !project.isOpenForInvestment() || !"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus())) return;
        List<UserAccount> investors = userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.INVESTOR)).stream()
                .filter(u -> !u.isSuspended() && u.getVerificationStatus() != VerificationStatus.REJECTED)
                .toList();
        String goalTxt = project.getFundingGoal() != null ? project.getFundingGoal().toPlainString() : "0";
        for (UserAccount inv : investors) {
            InvestorProfile prof = investorProfileRepo.findByUserAccountId(inv.getId()).orElse(null);
            List<String> reasons = evaluateThesisMatch(project, prof);
            boolean smartMatch = !reasons.isEmpty();
            String title = smartMatch
                    ? "★ Smart Match for Your Thesis: " + project.getProjectTitle()
                    : "New Project Open for Investment: " + project.getProjectTitle();
            String msg = smartMatch
                    ? company.getCompanyName() + " opened '" + project.getProjectTitle() + "' (Goal ₹" + goalTxt
                            + ") — Matches: " + String.join(", ", reasons) + "."
                    : company.getCompanyName() + " published '" + project.getProjectTitle()
                            + "' seeking ₹" + goalTxt + ".";
            VendorNotification n = new VendorNotification(
                    inv,
                    title,
                    truncate(msg, 500),
                    smartMatch ? "SMART_MATCH_PROJECT" : "PROJECT_OPEN_FOR_INVESTMENT",
                    project.getId()
            );
            vendorNotificationRepo.save(n);
        }
    }

    // ==================== FUNDRAISING REQUESTS & ADMIN APPROVAL ====================

    @Transactional
    public Map<String, Object> submitFundraisingRequest(CastingCompany company, Map<String, Object> body) {
        Long projectId = parseLong(body.get("projectId"));
        if (projectId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId is required.");
        }
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your casting company."));

        boolean requiresInvestment = body.containsKey("requiresExternalInvestment")
                ? Boolean.TRUE.equals(body.get("requiresExternalInvestment")) || "true".equalsIgnoreCase(str(body.get("requiresExternalInvestment")))
                : true;
        if (!requiresInvestment) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "External investment must be enabled before submitting a fundraising request.");
        }

        BigDecimal totalBudget = parseBigDecimal(body.get("totalProjectBudget"));
        if (totalBudget == null) totalBudget = project.getTotalEstimatedBudget();
        BigDecimal alreadyRaised = parseBigDecimal(body.get("alreadyRaisedAmount"));
        if (alreadyRaised == null) alreadyRaised = project.getAlreadyRaisedAmount() != null ? project.getAlreadyRaisedAmount() : BigDecimal.ZERO;
        BigDecimal requiredAmt = parseBigDecimal(body.get("requiredInvestmentAmount"));
        if (requiredAmt == null) requiredAmt = parseBigDecimal(body.get("fundingGoal"));
        if (requiredAmt == null) requiredAmt = project.getRequiredInvestmentAmount() != null ? project.getRequiredInvestmentAmount() : project.getFundingGoal();
        if (requiredAmt == null || requiredAmt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Required investment amount must be greater than zero.");
        }

        String purpose = nonBlank(str(body.get("investmentPurpose")), nonBlank(project.getInvestmentPurpose(), "Movie production & casting"));
        String proposal = nonBlank(str(body.get("investmentProposal")), nonBlank(project.getInvestmentProposal(), project.getLogline()));
        String expectedReturns = nonBlank(str(body.get("expectedReturns")), nonBlank(project.getExpectedReturns(), project.getEquityOrRevShareTerms()));
        String proposedTerms = nonBlank(str(body.get("proposedTerms")), nonBlank(expectedReturns, "Equity / Revenue Share"));
        String visibility = nonBlank(str(body.get("investmentVisibility")), nonBlank(project.getInvestmentVisibility(), "PUBLIC")).toUpperCase(Locale.ROOT);
        if (!Set.of("PUBLIC", "INVITE_ONLY").contains(visibility)) visibility = "PUBLIC";

        java.time.LocalDate deadline = project.getFundingDeadline();
        String dlStr = str(body.get("fundingDeadline"));
        if (!dlStr.isBlank()) {
            deadline = java.time.LocalDate.parse(dlStr);
        }

        Long targetInvestorUserId = parseLong(body.get("targetInvestorUserId"));
        if (targetInvestorUserId != null) {
            userAccountRepo.findById(targetInvestorUserId)
                    .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected target investor account not found."));
        }

        // Sync project fields and enforce Admin approval gate (never auto-publish)
        project.setRequiresExternalInvestment(true);
        project.setTotalEstimatedBudget(totalBudget);
        project.setAlreadyRaisedAmount(alreadyRaised);
        project.setRequiredInvestmentAmount(requiredAmt);
        project.setFundingGoal(requiredAmt);
        project.setInvestmentPurpose(truncate(purpose, 1000));
        project.setInvestmentProposal(proposal);
        project.setExpectedReturns(truncate(expectedReturns, 1000));
        project.setEquityOrRevShareTerms(truncate(proposedTerms, 1000));
        project.setInvestmentVisibility(visibility);
        project.setFundingDeadline(deadline);
        String pitchDeckUrl = str(body.get("pitchDeckUrl"));
        if (!pitchDeckUrl.isBlank()) {
            project.setPitchDeckUrl(truncate(pitchDeckUrl, 500));
        }
        project.setOpenForInvestment(false);
        project.setFundraisingApprovalStatus("PENDING_APPROVAL");
        project.setFundraisingSubmittedAt(LocalDateTime.now());
        projectRepo.save(project);

        FundraisingRequest fr = fundraisingRepo.findTopByProjectIdOrderByIdDesc(project.getId())
                .filter(existing -> "PENDING_APPROVAL".equalsIgnoreCase(existing.getStatus()))
                .orElseGet(FundraisingRequest::new);
        fr.setProject(project);
        fr.setCompany(company);
        fr.setTotalProjectBudget(totalBudget);
        fr.setAlreadyRaisedAmount(alreadyRaised);
        fr.setRequiredInvestmentAmount(requiredAmt);
        fr.setInvestmentPurpose(truncate(purpose, 1000));
        fr.setFundingDeadline(deadline);
        fr.setInvestmentProposal(proposal);
        fr.setExpectedReturns(truncate(expectedReturns, 1000));
        fr.setProposedTerms(truncate(proposedTerms, 1000));
        fr.setInvestmentVisibility(visibility);
        fr.setTargetInvestorUserId(targetInvestorUserId);
        fr.setStatus("PENDING_APPROVAL");
        fr.setSubmittedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        FundraisingRequest saved = fundraisingRepo.save(fr);

        final BigDecimal reqAmountFinal = requiredAmt;
        userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN)).forEach(admin ->
                vendorNotificationRepo.save(new VendorNotification(
                        admin,
                        "Fundraising Approval Needed: " + project.getProjectTitle(),
                        company.getCompanyName() + " submitted a fundraising request for ₹" + reqAmountFinal.toPlainString() + ".",
                        "FUNDRAISING_APPROVAL",
                        saved.getId()
                )));

        companyNotificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "Fundraising Request Submitted",
                "Fundraising request for '" + project.getProjectTitle() + "' (₹" + requiredAmt.toPlainString() + ") is pending Admin approval.");

        return toFundraisingRequestMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyFundraisingRequests(CastingCompany company) {
        return fundraisingRepo.findByCompanyIdOrderBySubmittedAtDescIdDesc(company.getId()).stream()
                .map(this::toFundraisingRequestMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listAdminFundraisingRequests(String statusFilter) {
        List<FundraisingRequest> rows = (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter))
                ? fundraisingRepo.findByStatusIgnoreCaseOrderBySubmittedAtDescIdDesc(statusFilter.trim())
                : fundraisingRepo.findAllByOrderBySubmittedAtDescIdDesc();
        return rows.stream().map(this::toFundraisingRequestMap).toList();
    }

    @Transactional
    public Map<String, Object> reviewFundraisingRequest(UserAccount admin, Long requestId, boolean approved, String remarks) {
        FundraisingRequest fr = fundraisingRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Fundraising request not found."));
        String status = approved ? "APPROVED" : "REJECTED";
        fr.setStatus(status);
        fr.setAdminRemarks(truncate(str(remarks), 1000));
        fr.setReviewedBy(admin.getFullName() + " (" + admin.getEmail() + ")");
        fr.setReviewedAt(LocalDateTime.now());
        fr.setUpdatedAt(LocalDateTime.now());
        FundraisingRequest saved = fundraisingRepo.save(fr);

        if (fr.getProductionHouseId() != null && phRepo != null && prodProjectRepo != null) {
            ProductionHouse ph = phRepo.findById(fr.getProductionHouseId()).orElse(null);
            ProductionProject pp = fr.getProductionProjectId() != null
                    ? prodProjectRepo.findById(fr.getProductionProjectId()).orElse(null) : null;
            if (pp != null) {
                pp.setFundraisingApprovalStatus(status);
                pp.setOpenForInvestment(approved);
                if (approved && (pp.getFundingGoal() == null || pp.getFundingGoal().compareTo(BigDecimal.ZERO) <= 0)) {
                    pp.setFundingGoal(fr.getRequiredInvestmentAmount());
                }
                pp.setUpdatedAt(LocalDateTime.now());
                prodProjectRepo.save(pp);
            }
            boolean pitchApproved = ph != null && complianceService.isProductionHousePitchAllowed(ph.getId());
            notifyPhParties(ph,
                    "Fundraising Request " + status + ": " + (pp != null ? pp.getProjectTitle() : "Project"),
                    approved
                            ? (pitchApproved
                                    ? "Approved by Admin! Your project is now live on the Investor Dashboard."
                                    : "Fundraising Request approved by Admin! Ensure your Section 42 certificates are approved to go live.")
                            : "Rejected by Admin." + (notBlank(remarks) ? " Remarks: " + remarks : ""),
                    "FUNDRAISING_" + status,
                    saved.getId());
            if (approved && pitchApproved && pp != null) {
                notifyInvestorsOfOpenPhProject(pp, ph);
                if (fr.getTargetInvestorUserId() != null) {
                    userAccountRepo.findById(fr.getTargetInvestorUserId())
                            .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                            .ifPresent(inv -> {
                                InvestmentRequest directReq = new InvestmentRequest();
                                directReq.setRequestCode("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                                directReq.setProjectId(pp.getId());
                                directReq.setProductionProjectId(pp.getId());
                                directReq.setProductionHouseId(ph.getId());
                                directReq.setInvestorUserId(inv.getId());
                                directReq.setAskAmount(fr.getRequiredInvestmentAmount() != null ? fr.getRequiredInvestmentAmount() : pp.getFundingGoal());
                                directReq.setProposedTerms(truncate(nonBlank(fr.getProposedTerms(), nonBlank(fr.getExpectedReturns(), "Equity / Revenue Share")), 1500));
                                directReq.setPitchMessage(truncate(nonBlank(fr.getInvestmentProposal(), nonBlank(fr.getInvestmentPurpose(), "Fundraising pitch approved by Admin.")), 3000));
                                directReq.setStatus("PENDING");
                                directReq.setCreatedAt(LocalDateTime.now());
                                directReq.setUpdatedAt(LocalDateTime.now());
                                InvestmentRequest savedReq = requestRepo.save(directReq);
                                vendorNotificationRepo.save(new VendorNotification(
                                        inv,
                                        "New Investment Pitch: " + pp.getProjectTitle(),
                                        ph.getCompanyName() + " sent you a direct pitch requesting ₹" + savedReq.getAskAmount().toPlainString() + ".",
                                        "COMPANY_PITCH",
                                        savedReq.getId()
                                ));
                            });
                }
            }
            return toFundraisingRequestMap(saved);
        }

        CastingProject project = fr.getProject();
        CastingCompany company = fr.getCompany();

        project.setFundraisingApprovalStatus(status);
        project.setFundraisingAdminRemarks(fr.getAdminRemarks());
        project.setFundraisingReviewedBy(fr.getReviewedBy());
        project.setFundraisingReviewedAt(fr.getReviewedAt());
        project.setOpenForInvestment(approved);
        if (approved && project.getFundingGoal() == null) {
            project.setFundingGoal(fr.getRequiredInvestmentAmount());
        }
        projectRepo.save(project);

        boolean pitchProfileApproved = complianceService.isMarketplacePitchAllowed(company.getId());
        notifyCompanyParties(company,
                "Fundraising Request " + status + ": " + project.getProjectTitle(),
                approved
                        ? (pitchProfileApproved
                                ? "Approved by Admin! Your project is now live on the Investor Dashboard."
                                : "Fundraising Request approved by Admin! Note: Your Section 42 certificates must also be approved by Admin before you can raise funds or pitch investors.")
                        : "Rejected by Admin." + (notBlank(remarks) ? " Remarks: " + remarks : ""),
                "FUNDRAISING_" + status,
                saved.getId());

        if (approved && pitchProfileApproved) {
            notifyInvestorsOfOpenProject(project, company);
            if (fr.getTargetInvestorUserId() != null
                    && userAccountRepo.findById(fr.getTargetInvestorUserId())
                            .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                            .isPresent()) {
                Map<String, Object> pitchPayload = new LinkedHashMap<>();
                pitchPayload.put("projectId", project.getId());
                pitchPayload.put("investorUserId", fr.getTargetInvestorUserId());
                pitchPayload.put("askAmount", fr.getRequiredInvestmentAmount() != null ? fr.getRequiredInvestmentAmount() : project.getFundingGoal());
                pitchPayload.put("proposedTerms", nonBlank(fr.getProposedTerms(), nonBlank(fr.getExpectedReturns(), "Equity / Revenue Share")));
                pitchPayload.put("pitchMessage", nonBlank(fr.getInvestmentProposal(), nonBlank(fr.getInvestmentPurpose(), "Fundraising pitch approved by Admin.")));
                sendDirectPitch(company, pitchPayload);
            }
        }
        return toFundraisingRequestMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getProjectBudgetBreakdown(Long projectId) {
        return budgetItemRepo.findByProjectIdOrderByIdDesc(projectId).stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("category", b.getCategory());
            m.put("lineItemTitle", b.getLineItemTitle());
            m.put("allocatedAmount", b.getAllocatedAmount());
            m.put("spentAmount", b.getSpentAmount());
            m.put("plannedAmount", b.getAllocatedAmount());
            m.put("actualSpent", b.getSpentAmount());
            m.put("notes", nonBlank(b.getNotes(), ""));
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCompanyProjectBudgetSummary(CastingCompany company, Long projectId) {
        CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your casting company."));
        List<ProjectBudgetItem> rows = budgetItemRepo.findByProjectIdOrderByIdDesc(projectId);
        BigDecimal totalPlanned = rows.stream()
                .map(b -> b.getAllocatedAmount() != null ? b.getAllocatedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalActualSpent = rows.stream()
                .map(b -> b.getSpentAmount() != null ? b.getSpentAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        List<Map<String, Object>> items = rows.stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("category", nonBlank(b.getCategory(), "Production"));
            m.put("lineItemTitle", nonBlank(b.getLineItemTitle(), ""));
            BigDecimal alloc = b.getAllocatedAmount() != null ? b.getAllocatedAmount() : BigDecimal.ZERO;
            BigDecimal spent = b.getSpentAmount() != null ? b.getSpentAmount() : BigDecimal.ZERO;
            m.put("plannedAmount", alloc);
            m.put("actualSpent", spent);
            String derivedStatus = (alloc.compareTo(BigDecimal.ZERO) > 0 && spent.compareTo(alloc) >= 0)
                    ? "PAID" : (spent.compareTo(BigDecimal.ZERO) > 0 ? "PARTIAL" : "PLANNED");
            m.put("paymentStatus", derivedStatus);
            return m;
        }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectId", project.getId());
        out.put("projectTitle", project.getProjectTitle());
        out.put("totalEstimatedBudget", project.getTotalEstimatedBudget() != null ? project.getTotalEstimatedBudget() : BigDecimal.ZERO);
        out.put("totalPlanned", totalPlanned);
        out.put("totalActualSpent", totalActualSpent);
        out.put("items", items);
        return out;
    }

    public Map<String, Object> toFundraisingRequestMap(FundraisingRequest fr) {
        if (fr.getProductionHouseId() != null && phRepo != null && prodProjectRepo != null) {
            ProductionHouse ph = phRepo.findById(fr.getProductionHouseId()).orElse(null);
            ProductionProject pp = fr.getProductionProjectId() != null
                    ? prodProjectRepo.findById(fr.getProductionProjectId()).orElse(null) : null;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", fr.getId());
            m.put("requestCode", fr.getId() != null ? String.format("FR-%05d", fr.getId()) : "FR-NEW");
            m.put("projectId", pp != null ? pp.getId() : fr.getProductionProjectId());
            m.put("projectTitle", pp != null ? pp.getProjectTitle() : "");
            m.put("genre", pp != null ? nonBlank(pp.getGenre(), nonBlank(pp.getProjectType(), "")) : "");
            m.put("productionHouseId", fr.getProductionHouseId());
            m.put("companyId", fr.getProductionHouseId());
            m.put("companyName", ph != null ? ph.getCompanyName() : "");
            m.put("productionHouseName", ph != null ? ph.getCompanyName() : "");
            m.put("totalProjectBudget", fr.getTotalProjectBudget() != null ? fr.getTotalProjectBudget() : BigDecimal.ZERO);
            m.put("alreadyRaisedAmount", fr.getAlreadyRaisedAmount() != null ? fr.getAlreadyRaisedAmount() : BigDecimal.ZERO);
            m.put("requiredInvestmentAmount", fr.getRequiredInvestmentAmount() != null ? fr.getRequiredInvestmentAmount() : BigDecimal.ZERO);
            m.put("investmentPurpose", nonBlank(fr.getInvestmentPurpose(), ""));
            m.put("fundingDeadline", fr.getFundingDeadline() != null ? fr.getFundingDeadline().toString() : "");
            m.put("investmentProposal", nonBlank(fr.getInvestmentProposal(), ""));
            m.put("expectedReturns", nonBlank(fr.getExpectedReturns(), ""));
            m.put("proposedTerms", nonBlank(fr.getProposedTerms(), ""));
            m.put("investmentVisibility", nonBlank(fr.getInvestmentVisibility(), "PUBLIC"));
            m.put("targetInvestorUserId", fr.getTargetInvestorUserId());
            if (fr.getTargetInvestorUserId() != null) {
                userAccountRepo.findById(fr.getTargetInvestorUserId()).ifPresent(inv -> m.put("targetInvestorName", inv.getFullName()));
            }
            m.put("status", fr.getStatus());
            m.put("adminRemarks", nonBlank(fr.getAdminRemarks(), ""));
            m.put("reviewedBy", nonBlank(fr.getReviewedBy(), ""));
            m.put("submittedAt", fr.getSubmittedAt() != null ? fr.getSubmittedAt().toString() : "");
            m.put("reviewedAt", fr.getReviewedAt() != null ? fr.getReviewedAt().toString() : "");
            if (pp != null) {
                Map<String, Object> syn = buildPhSyndicateStats(pp);
                m.put("amountRaised", syn.get("amountRaised"));
                m.put("fundingProgressPct", syn.get("fundingProgressPct"));
                m.put("syndicateInvestorsCount", syn.get("coInvestorsCount"));
                m.put("remainingFundingGoal", syn.get("remainingFundingGoal"));
                m.put("isFullyFunded", syn.get("isFullyFunded"));
            } else {
                m.put("amountRaised", BigDecimal.ZERO);
                m.put("fundingProgressPct", 0);
                m.put("syndicateInvestorsCount", 0L);
                m.put("remainingFundingGoal", BigDecimal.ZERO);
                m.put("isFullyFunded", false);
            }
            m.put("readiness", Map.of("readinessLabel", "Production House Slate"));
            return m;
        }
        CastingProject p = fr.getProject();
        CastingCompany c = fr.getCompany();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", fr.getId());
        m.put("requestCode", fr.getId() != null ? String.format("FR-%05d", fr.getId()) : "FR-NEW");
        m.put("projectId", p != null ? p.getId() : null);
        m.put("projectTitle", p != null ? p.getProjectTitle() : "");
        m.put("genre", p != null ? nonBlank(p.getGenre(), nonBlank(p.getProjectType(), "")) : "");
        m.put("companyId", c != null ? c.getId() : null);
        m.put("companyName", c != null ? c.getCompanyName() : "");
        m.put("castingCompanyName", c != null ? c.getCompanyName() : "");
        m.put("totalProjectBudget", fr.getTotalProjectBudget() != null ? fr.getTotalProjectBudget() : BigDecimal.ZERO);
        m.put("alreadyRaisedAmount", fr.getAlreadyRaisedAmount() != null ? fr.getAlreadyRaisedAmount() : BigDecimal.ZERO);
        m.put("requiredInvestmentAmount", fr.getRequiredInvestmentAmount() != null ? fr.getRequiredInvestmentAmount() : BigDecimal.ZERO);
        m.put("investmentPurpose", nonBlank(fr.getInvestmentPurpose(), ""));
        m.put("fundingDeadline", fr.getFundingDeadline() != null ? fr.getFundingDeadline().toString() : "");
        m.put("investmentProposal", nonBlank(fr.getInvestmentProposal(), ""));
        m.put("expectedReturns", nonBlank(fr.getExpectedReturns(), ""));
        m.put("proposedTerms", nonBlank(fr.getProposedTerms(), ""));
        m.put("pitchDeckUrl", p != null ? nonBlank(p.getPitchDeckUrl(), "") : "");
        m.put("investmentVisibility", nonBlank(fr.getInvestmentVisibility(), "PUBLIC"));
        m.put("targetInvestorUserId", fr.getTargetInvestorUserId());
        if (fr.getTargetInvestorUserId() != null) {
            userAccountRepo.findById(fr.getTargetInvestorUserId()).ifPresent(inv -> m.put("targetInvestorName", inv.getFullName()));
        }
        m.put("status", fr.getStatus());
        m.put("adminRemarks", nonBlank(fr.getAdminRemarks(), ""));
        m.put("reviewedBy", nonBlank(fr.getReviewedBy(), ""));
        m.put("submittedAt", fr.getSubmittedAt() != null ? fr.getSubmittedAt().toString() : "");
        m.put("reviewedAt", fr.getReviewedAt() != null ? fr.getReviewedAt().toString() : "");
        if (p != null) {
            Map<String, Object> syn = buildSyndicateStats(p);
            m.put("amountRaised", syn.get("amountRaised"));
            m.put("fundingProgressPct", syn.get("fundingProgressPct"));
            m.put("syndicateInvestorsCount", syn.get("coInvestorsCount"));
            m.put("remainingFundingGoal", syn.get("remainingFundingGoal"));
            m.put("isFullyFunded", syn.get("isFullyFunded"));
            m.put("readiness", buildProjectReadiness(p));
        } else {
            m.put("amountRaised", BigDecimal.ZERO);
            m.put("fundingProgressPct", 0);
            m.put("syndicateInvestorsCount", 0L);
            m.put("remainingFundingGoal", BigDecimal.ZERO);
            m.put("isFullyFunded", false);
            m.put("readiness", Map.of());
        }
        return m;
    }

    // ==================== SHARED HELPERS ====================

    private InvestmentDeal createNewDeal(
            CastingProject project,
            Long companyId,
            Long investorUserId,
            Long requestId,
            String stage,
            BigDecimal amount,
            String terms,
            String notes
    ) {
        InvestmentDeal deal = new InvestmentDeal();
        deal.setDealCode("DEAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        deal.setProjectId(project.getId());
        deal.setCastingCompanyId(companyId);
        deal.setInvestorUserId(investorUserId);
        deal.setInvestmentRequestId(requestId);
        deal.setDealStage(stage);
        deal.setCommittedAmount(amount != null ? amount : BigDecimal.ZERO);
        deal.setAgreedTerms(truncate(notBlank(terms) ? terms : nonBlank(project.getEquityOrRevShareTerms(), ""), 1500));
        deal.setNotes(truncate(str(notes), 2000));
        deal.setCreatedAt(LocalDateTime.now());
        deal.setUpdatedAt(LocalDateTime.now());
        return deal;
    }

    private void recomputeProjectAmountRaised(Long projectId) {
        CastingProject project = projectRepo.findById(projectId).orElse(null);
        if (project == null) return;
        BigDecimal committedSum = dealRepo.findByProjectId(projectId).stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null)
                .map(InvestmentDeal::getCommittedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        project.setAmountRaised(committedSum);
        projectRepo.save(project);
    }

    private InvestmentDealMessage saveDealMessageInternal(InvestmentDeal deal, Long senderUserId, String senderName, String roleLabel, String text) {
        InvestmentDealMessage m = new InvestmentDealMessage();
        m.setDealId(deal.getId());
        m.setProjectId(deal.getProjectId());
        m.setSenderUserId(senderUserId);
        m.setSenderName(truncate(senderName, 150));
        m.setSenderRoleLabel(roleLabel);
        m.setMessageText(truncate(text, 2500));
        m.setCreatedAt(LocalDateTime.now());
        return messageRepo.save(m);
    }

    private List<Map<String, Object>> listDealMessagesRaw(Long dealId) {
        return messageRepo.findByDealIdOrderByIdAsc(dealId).stream().map(this::toMessageMap).toList();
    }

    private void notifyCompanyParties(CastingCompany company, String title, String message, String type, Long refId) {
        if (company == null) return;
        companyNotificationService.notifyCompany(company.getId(), company.getCompanyEmail(), title, message);
        if (company.getCompanyEmail() != null) {
            userAccountRepo.findByEmailAndRole(company.getCompanyEmail().toLowerCase(Locale.ROOT), UserRole.CASTING)
                    .ifPresent(u -> vendorNotificationRepo.save(new VendorNotification(u, title, message, type, refId)));
        }
    }

    public void notifyPhParties(ProductionHouse ph, String title, String message, String type, Long refId) {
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

    private void notifyInvestorsOfOpenPhProject(ProductionProject pp, ProductionHouse ph) {
        if (pp == null || ph == null) return;
        for (UserAccount inv : userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.INVESTOR))) {
            if (inv.isSuspended()) continue;
            vendorNotificationRepo.save(new VendorNotification(
                    inv,
                    "New Production House Project Open: " + pp.getProjectTitle(),
                    ph.getCompanyName() + " opened '" + pp.getProjectTitle() + "' for funding.",
                    "MARKETPLACE_PROJECT_OPEN",
                    pp.getId()
            ));
        }
    }

    private void recomputePhProjectAmountRaised(Long ppId) {
        if (prodProjectRepo == null || ppId == null) return;
        prodProjectRepo.findById(ppId).ifPresent(pp -> {
            BigDecimal sum = dealRepo.findByProductionProjectId(ppId).stream()
                    .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null)
                    .map(InvestmentDeal::getCommittedAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            pp.setAlreadyRaisedAmount(sum);
            pp.setUpdatedAt(LocalDateTime.now());
            prodProjectRepo.save(pp);
        });
    }

    private Map<String, Object> buildPhSyndicateStats(ProductionProject p) {
        BigDecimal goal = p.getFundingGoal() != null ? p.getFundingGoal() : BigDecimal.ZERO;
        List<InvestmentDeal> deals = dealRepo.findByProductionProjectId(p.getId());
        BigDecimal dealRaised = deals.stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null)
                .map(InvestmentDeal::getCommittedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long coInvestorsCount = deals.stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null && d.getCommittedAmount().compareTo(BigDecimal.ZERO) > 0)
                .map(InvestmentDeal::getInvestorUserId)
                .distinct()
                .count();
        BigDecimal initialRaised = p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO;
        BigDecimal raised = dealRaised.compareTo(BigDecimal.ZERO) > 0 ? dealRaised : initialRaised;
        int pct = goal.compareTo(BigDecimal.ZERO) > 0
                ? raised.multiply(BigDecimal.valueOf(100)).divide(goal, 0, RoundingMode.HALF_UP).min(BigDecimal.valueOf(100)).intValue()
                : 0;
        BigDecimal remaining = goal.compareTo(BigDecimal.ZERO) > 0 ? goal.subtract(raised).max(BigDecimal.ZERO) : BigDecimal.ZERO;
        boolean fullyFunded = goal.compareTo(BigDecimal.ZERO) > 0 && raised.compareTo(goal) >= 0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("amountRaised", raised);
        out.put("fundingProgressPct", pct);
        out.put("coInvestorsCount", coInvestorsCount);
        out.put("remainingFundingGoal", remaining);
        out.put("isFullyFunded", fullyFunded);
        return out;
    }

    private Map<String, Object> toMarketplaceProductionProjectMap(ProductionProject p, ProductionHouse ph, InvestorProfile viewerProfile) {
        BigDecimal goal = p.getFundingGoal() != null ? p.getFundingGoal() : BigDecimal.ZERO;
        Map<String, Object> syn = buildPhSyndicateStats(p);
        BigDecimal raised = (BigDecimal) syn.get("amountRaised");
        int pct = (Integer) syn.get("fundingProgressPct");
        BigDecimal initialRaised = p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO;
        String viewerTier = viewerProfile != null ? refreshAndGetEffectiveTier(viewerProfile) : "FREE";
        boolean hasPaidNdaTier = "PRO".equals(viewerTier) || "ENTERPRISE".equals(viewerTier);
        boolean ndaSigned = hasPaidNdaTier && hasSignedNda(viewerProfile, p.getId());
        boolean unlocked = hasPaidNdaTier && ndaSigned;
        BigDecimal projectedRoi = extractRoiPercent(nonBlank(p.getExpectedReturns(), p.getProposedTerms()));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("projectId", p.getId());
        m.put("productionHouseId", ph != null ? ph.getId() : null);
        m.put("companyId", ph != null ? ph.getId() : null);
        m.put("companyName", hasPaidNdaTier ? (ph != null ? ph.getCompanyName() : "Production House") : ("Locked Production House #" + (ph != null ? ph.getId() : 0)));
        m.put("companyCity", hasPaidNdaTier ? (ph != null ? nonBlank(ph.getCity(), "") : "") : "Locked");
        m.put("companyVerified", ph != null && ph.isVerifiedBadge());
        m.put("projectTitle", hasPaidNdaTier ? p.getProjectTitle() : ("Locked Project #" + p.getId()));
        m.put("projectType", nonBlank(p.getProjectType(), ""));
        m.put("genre", nonBlank(p.getGenre(), nonBlank(p.getProjectType(), "")));
        m.put("projectLanguage", nonBlank(p.getProjectLanguage(), ""));
        m.put("logline", hasPaidNdaTier ? nonBlank(p.getLogline(), nonBlank(p.getProjectDetails(), "")) : "Take a subscription pass inside your dashboard to view full pitch details.");
        m.put("productionStage", nonBlank(p.getProductionStage(), ""));
        m.put("totalEstimatedBudget", unlocked && p.getTotalEstimatedBudget() != null ? p.getTotalEstimatedBudget() : BigDecimal.ZERO);
        m.put("alreadyRaisedAmount", initialRaised);
        m.put("requiredInvestmentAmount", goal);
        m.put("fundingDeadline", p.getFundingDeadline() != null ? p.getFundingDeadline().toString() : "");
        m.put("investmentProposal", unlocked ? nonBlank(p.getInvestmentProposal(), "") : "");
        m.put("expectedReturns", unlocked
                ? nonBlank(p.getExpectedReturns(), nonBlank(p.getProposedTerms(), ""))
                : (hasPaidNdaTier ? "Sign NDA to reveal financial returns & projections" : "PRO / ENTERPRISE Required (NDA-Gated)"));
        m.put("projectedRoiPercent", projectedRoi != null ? projectedRoi : BigDecimal.ZERO);
        m.put("fundraisingApprovalStatus", nonBlank(p.getFundraisingApprovalStatus(), "APPROVED"));
        m.put("fundingGoal", goal);
        m.put("amountRaised", raised);
        m.put("fundingProgressPct", pct);
        m.put("coInvestorsCount", syn.get("coInvestorsCount"));
        m.put("remainingFundingGoal", syn.get("remainingFundingGoal"));
        m.put("isFullyFunded", syn.get("isFullyFunded"));
        m.put("readiness", Map.of("readinessLabel", "Verified Production House"));
        m.put("isSmartMatch", false);
        m.put("smartMatchReasons", List.of());
        m.put("equityOrRevShareTerms", unlocked ? nonBlank(p.getProposedTerms(), "") : "Confidential — NDA Protected");
        m.put("pitchDeckUrl", "");
        m.put("projectPosterPath", hasPaidNdaTier ? nonBlank(p.getPosterUrl(), "") : "");
        m.put("postedDate", p.getCreatedAt() != null ? p.getCreatedAt().toLocalDate().toString() : "");
        m.put("budgetBreakdown", List.of());
        m.put("ndaRequired", true);
        m.put("requiresPass", !hasPaidNdaTier);
        m.put("requiresUpgradeForNda", !hasPaidNdaTier);
        m.put("ndaSigned", ndaSigned);
        m.put("financialsUnlocked", unlocked);
        m.put("isPromoted", p.isPromotedForInvestors());
        m.put("promoted", p.isPromotedForInvestors());
        return m;
    }

    public List<Map<String, Object>> enrichRequests(List<InvestmentRequest> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Long, CastingProject> projectsById = projectRepo.findAll().stream().collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> companiesById = companyRepo.findAll().stream().collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, ProductionProject> prodProjsById = prodProjectRepo != null
                ? prodProjectRepo.findAll().stream().collect(Collectors.toMap(ProductionProject::getId, Function.identity())) : Map.of();
        Map<Long, ProductionHouse> phsById = phRepo != null
                ? phRepo.findAll().stream().collect(Collectors.toMap(ProductionHouse::getId, Function.identity())) : Map.of();
        Map<Long, UserAccount> usersById = userAccountRepo.findAll().stream().collect(Collectors.toMap(UserAccount::getId, Function.identity()));

        return rows.stream().map(r -> {
            boolean isPh = r.getProductionHouseId() != null;
            ProductionProject pp = isPh ? prodProjsById.get(r.getProductionProjectId() != null ? r.getProductionProjectId() : r.getProjectId()) : null;
            ProductionHouse ph = isPh ? phsById.get(r.getProductionHouseId()) : null;
            CastingProject p = !isPh ? projectsById.get(r.getProjectId()) : null;
            CastingCompany c = (!isPh && r.getCastingCompanyId() != null) ? companiesById.get(r.getCastingCompanyId()) : null;
            UserAccount inv = usersById.get(r.getInvestorUserId());
            InvestorProfile invProf = inv != null ? investorProfileRepo.findByUserAccountId(inv.getId()).orElse(null) : null;

            Long effectiveProjId = isPh ? (pp != null ? pp.getId() : r.getProjectId()) : r.getProjectId();
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("requestId", r.getId());
            m.put("requestCode", r.getRequestCode());
            m.put("projectId", effectiveProjId);
            m.put("productionHouseId", r.getProductionHouseId());
            m.put("castingCompanyId", r.getCastingCompanyId());
            m.put("investorId", r.getInvestorUserId());
            m.put("askAmount", r.getAskAmount());
            m.put("proposedTerms", nonBlank(r.getProposedTerms(), ""));
            m.put("pitchMessage", nonBlank(r.getPitchMessage(), ""));
            m.put("status", r.getStatus());
            m.put("priorityLevel", nonBlank(r.getPriorityLevel(), "NORMAL"));
            m.put("direction", nonBlank(r.getDirection(), "COMPANY_TO_INVESTOR"));
            m.put("investorTier", invProf != null ? refreshAndGetEffectiveTier(invProf) : "FREE");
            m.put("investorResponseNote", nonBlank(r.getInvestorResponseNote(), ""));
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");

            m.put("projectTitle", isPh ? (pp != null ? pp.getProjectTitle() : "Project #" + effectiveProjId) : (p != null ? p.getProjectTitle() : "Project #" + r.getProjectId()));
            m.put("projectType", isPh ? (pp != null ? nonBlank(pp.getProjectType(), "") : "") : (p != null ? nonBlank(p.getProjectType(), "") : ""));
            m.put("projectLanguage", isPh ? (pp != null ? nonBlank(pp.getProjectLanguage(), "") : "") : (p != null ? nonBlank(p.getProjectLanguage(), "") : ""));
            m.put("logline", isPh ? (pp != null ? nonBlank(pp.getLogline(), nonBlank(pp.getProjectDetails(), "")) : "") : (p != null ? nonBlank(p.getLogline(), nonBlank(p.getProjectDetails(), "")) : ""));
            m.put("fundingGoal", isPh ? (pp != null && pp.getFundingGoal() != null ? pp.getFundingGoal() : BigDecimal.ZERO) : (p != null && p.getFundingGoal() != null ? p.getFundingGoal() : BigDecimal.ZERO));
            m.put("amountRaised", isPh ? (pp != null && pp.getAlreadyRaisedAmount() != null ? pp.getAlreadyRaisedAmount() : BigDecimal.ZERO) : (p != null && p.getAmountRaised() != null ? p.getAmountRaised() : BigDecimal.ZERO));
            m.put("productionStage", isPh ? (pp != null ? nonBlank(pp.getProductionStage(), "") : "") : (p != null ? nonBlank(p.getProductionStage(), nonBlank(p.getProjectStage(), "")) : ""));
            m.put("expectedTimeline", (!isPh && p != null) ? nonBlank(p.getExpectedTimeline(), "") : "");
            boolean invCanViewNda = invProf != null && !"FREE".equals(refreshAndGetEffectiveTier(invProf))
                    && hasSignedNda(invProf, effectiveProjId);
            m.put("ndaSigned", invCanViewNda);
            m.put("hasPitchDeck", !isPh && p != null && notBlank(p.getPitchDeckUrl()));
            m.put("pitchDeckUrl", (!isPh && p != null && invCanViewNda) ? nonBlank(p.getPitchDeckUrl(), "") : "");
            m.put("expectedReturns", isPh ? (pp != null ? nonBlank(pp.getExpectedReturns(), nonBlank(pp.getProposedTerms(), "")) : "") : (p != null ? nonBlank(p.getExpectedReturns(), nonBlank(p.getEquityOrRevShareTerms(), "")) : ""));
            m.put("totalEstimatedBudget", isPh ? ((pp != null && invCanViewNda && pp.getTotalEstimatedBudget() != null) ? pp.getTotalEstimatedBudget() : BigDecimal.ZERO)
                    : ((p != null && invCanViewNda && p.getTotalEstimatedBudget() != null) ? p.getTotalEstimatedBudget() : BigDecimal.ZERO));
            m.put("budgetBreakdown", (!isPh && p != null && invCanViewNda) ? getProjectBudgetBreakdown(p.getId()) : List.of());

            m.put("companyName", isPh ? (ph != null ? ph.getCompanyName() : "Production House") : (c != null ? c.getCompanyName() : "Production House"));
            m.put("companyCity", isPh ? (ph != null ? nonBlank(ph.getCity(), "") : "") : (c != null ? nonBlank(c.getCity(), "") : ""));
            m.put("companyVerified", isPh ? (ph != null && ph.isVerifiedBadge()) : (c != null && c.isVerifiedBadge()));
            m.put("companyLogoPath", isPh ? (ph != null ? nonBlank(ph.getLogoUrl(), "") : "") : (c != null ? nonBlank(c.getCompanyLogoPath(), "") : ""));

            m.put("investorName", invProf != null ? invProf.getInvestorName() : (inv != null ? inv.getFullName() : "Investor"));
            m.put("investorFirm", invProf != null ? nonBlank(invProf.getFirmName(), "") : "");
            m.put("investorVerified", invProf != null && invProf.isVerified());
            InvestmentDeal pairedDeal = (isPh ? dealRepo.findByProductionProjectId(effectiveProjId) : dealRepo.findByProjectId(r.getProjectId())).stream()
                    .filter(d -> Objects.equals(d.getInvestorUserId(), r.getInvestorUserId()))
                    .max(Comparator.comparing(InvestmentDeal::getId))
                    .orElse(null);
            m.put("dealId", pairedDeal != null ? pairedDeal.getId() : null);
            m.putAll(complianceService.buildComplianceOverlay(r, pairedDeal));
            return m;
        }).toList();
    }

    public List<Map<String, Object>> enrichDeals(List<InvestmentDeal> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Long, CastingProject> projectsById = projectRepo.findAll().stream().collect(Collectors.toMap(CastingProject::getId, Function.identity()));
        Map<Long, CastingCompany> companiesById = companyRepo.findAll().stream().collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, ProductionProject> prodProjsById = prodProjectRepo != null
                ? prodProjectRepo.findAll().stream().collect(Collectors.toMap(ProductionProject::getId, Function.identity())) : Map.of();
        Map<Long, ProductionHouse> phsById = phRepo != null
                ? phRepo.findAll().stream().collect(Collectors.toMap(ProductionHouse::getId, Function.identity())) : Map.of();
        Map<Long, UserAccount> usersById = userAccountRepo.findAll().stream().collect(Collectors.toMap(UserAccount::getId, Function.identity()));

        return rows.stream().map(d -> {
            boolean isPh = d.getProductionHouseId() != null;
            Long effProjId = isPh ? (d.getProductionProjectId() != null ? d.getProductionProjectId() : d.getProjectId()) : d.getProjectId();
            ProductionProject pp = isPh ? prodProjsById.get(effProjId) : null;
            ProductionHouse ph = isPh ? phsById.get(d.getProductionHouseId()) : null;
            CastingProject p = !isPh ? projectsById.get(d.getProjectId()) : null;
            CastingCompany c = (!isPh && d.getCastingCompanyId() != null) ? companiesById.get(d.getCastingCompanyId()) : null;
            UserAccount inv = usersById.get(d.getInvestorUserId());
            InvestorProfile invProf = inv != null ? investorProfileRepo.findByUserAccountId(inv.getId()).orElse(null) : null;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dealId", d.getId());
            m.put("dealCode", d.getDealCode());
            m.put("projectId", effProjId);
            m.put("productionHouseId", d.getProductionHouseId());
            m.put("castingCompanyId", d.getCastingCompanyId());
            m.put("investorId", d.getInvestorUserId());
            m.put("investmentRequestId", d.getInvestmentRequestId());
            m.put("dealStage", d.getDealStage());
            m.put("pipelineStageLabel", toPipelineLabel(d.getDealStage()));
            m.put("priorityLevel", nonBlank(d.getPriorityLevel(), invProf != null ? resolvePriorityLevel(refreshAndGetEffectiveTier(invProf)) : "NORMAL"));
            boolean ndaSigned = d.isNdaSigned() || (invProf != null && hasSignedNda(invProf, effProjId));
            m.put("ndaSigned", ndaSigned);
            m.put("ndaSignedAt", d.getNdaSignedAt() != null ? d.getNdaSignedAt().toString() : "");
            m.put("tranches", parseTranches(d.getTranchesJson(), d.getCommittedAmount()));
            BigDecimal roiPct = d.getProjectedRoiPercent() != null
                    ? d.getProjectedRoiPercent()
                    : (isPh ? (pp != null ? extractRoiPercent(nonBlank(pp.getExpectedReturns(), pp.getProposedTerms())) : null)
                            : (p != null ? extractRoiPercent(nonBlank(p.getExpectedReturns(), p.getEquityOrRevShareTerms())) : null));
            m.put("projectedRoiPercent", roiPct != null ? roiPct : BigDecimal.ZERO);
            m.put("committedAmount", d.getCommittedAmount());
            BigDecimal actualReturned = d.getActualReturnedAmount() != null ? d.getActualReturnedAmount() : BigDecimal.ZERO;
            BigDecimal committedVal = d.getCommittedAmount() != null ? d.getCommittedAmount() : BigDecimal.ZERO;
            BigDecimal realizedRoiPct = committedVal.compareTo(BigDecimal.ZERO) > 0
                    ? actualReturned.multiply(BigDecimal.valueOf(100)).divide(committedVal, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            m.put("actualReturnedAmount", actualReturned);
            m.put("realizedRoiPercent", realizedRoiPct);
            m.put("agreedTerms", nonBlank(d.getAgreedTerms(), ""));
            m.put("termSheetTitle", nonBlank(d.getTermSheetTitle(), ""));
            m.put("equityOrSharePercent", d.getEquityOrSharePercent());
            m.put("recoupmentPriority", nonBlank(d.getRecoupmentPriority(), ""));
            m.put("termSheetNotes", nonBlank(d.getTermSheetNotes(), ""));
            m.put("termSheetStatus", nonBlank(d.getTermSheetStatus(), "NONE"));
            m.put("termSheetSentAt", d.getTermSheetSentAt() != null ? d.getTermSheetSentAt().toString() : "");
            m.put("termSheetSignedBy", nonBlank(d.getTermSheetSignedBy(), ""));
            m.put("termSheetSignedAt", d.getTermSheetSignedAt() != null ? d.getTermSheetSignedAt().toString() : "");
            m.put("notes", nonBlank(d.getNotes(), ""));
            m.put("updatedAt", d.getUpdatedAt() != null ? d.getUpdatedAt().toString() : "");

            m.put("projectTitle", isPh ? (pp != null ? pp.getProjectTitle() : "Project #" + effProjId) : (p != null ? p.getProjectTitle() : "Project #" + d.getProjectId()));
            m.put("projectType", isPh ? (pp != null ? nonBlank(pp.getProjectType(), "") : "") : (p != null ? nonBlank(p.getProjectType(), "") : ""));
            m.put("genre", isPh ? (pp != null ? nonBlank(pp.getGenre(), nonBlank(pp.getProjectType(), "")) : "") : (p != null ? nonBlank(p.getGenre(), nonBlank(p.getProjectType(), "")) : ""));
            m.put("fundingGoal", isPh ? (pp != null && pp.getFundingGoal() != null ? pp.getFundingGoal() : BigDecimal.ZERO) : (p != null && p.getFundingGoal() != null ? p.getFundingGoal() : BigDecimal.ZERO));
            if (isPh && pp != null) {
                Map<String, Object> syn = buildPhSyndicateStats(pp);
                m.put("amountRaised", syn.get("amountRaised"));
                m.put("fundingProgressPct", syn.get("fundingProgressPct"));
                m.put("coInvestorsCount", syn.get("coInvestorsCount"));
                m.put("remainingFundingGoal", syn.get("remainingFundingGoal"));
                m.put("isFullyFunded", syn.get("isFullyFunded"));
                m.put("readiness", Map.of("readinessLabel", "Verified Production House"));
            } else if (!isPh && p != null) {
                Map<String, Object> syn = buildSyndicateStats(p);
                m.put("amountRaised", syn.get("amountRaised"));
                m.put("fundingProgressPct", syn.get("fundingProgressPct"));
                m.put("coInvestorsCount", syn.get("coInvestorsCount"));
                m.put("remainingFundingGoal", syn.get("remainingFundingGoal"));
                m.put("isFullyFunded", syn.get("isFullyFunded"));
                m.put("readiness", buildProjectReadiness(p));
            } else {
                m.put("amountRaised", BigDecimal.ZERO);
                m.put("fundingProgressPct", 0);
                m.put("coInvestorsCount", 0L);
                m.put("remainingFundingGoal", BigDecimal.ZERO);
                m.put("isFullyFunded", false);
                m.put("readiness", Map.of());
            }
            m.put("payouts", payoutRepo.findByDealIdOrderByPayoutDateDescIdDesc(d.getId()).stream().map(this::toPayoutMap).toList());
            m.put("productionStage", isPh ? (pp != null ? nonBlank(pp.getProductionStage(), "") : "") : (p != null ? nonBlank(p.getProductionStage(), nonBlank(p.getProjectStage(), "")) : ""));
            boolean unlockedNda = invProf != null && !"FREE".equals(refreshAndGetEffectiveTier(invProf)) && ndaSigned;
            m.put("hasPitchDeck", !isPh && p != null && notBlank(p.getPitchDeckUrl()));
            m.put("pitchDeckUrl", (!isPh && p != null && unlockedNda) ? nonBlank(p.getPitchDeckUrl(), "") : "");
            m.put("expectedReturns", isPh ? (pp != null ? nonBlank(pp.getExpectedReturns(), nonBlank(pp.getProposedTerms(), "")) : "") : (p != null ? nonBlank(p.getExpectedReturns(), nonBlank(p.getEquityOrRevShareTerms(), "")) : ""));
            m.put("totalEstimatedBudget", isPh ? ((pp != null && unlockedNda && pp.getTotalEstimatedBudget() != null) ? pp.getTotalEstimatedBudget() : BigDecimal.ZERO)
                    : ((p != null && unlockedNda && p.getTotalEstimatedBudget() != null) ? p.getTotalEstimatedBudget() : BigDecimal.ZERO));
            m.put("budgetBreakdown", (!isPh && p != null && unlockedNda) ? getProjectBudgetBreakdown(p.getId()) : List.of());

            m.put("companyName", isPh ? (ph != null ? ph.getCompanyName() : "Production House") : (c != null ? c.getCompanyName() : "Production House"));
            m.put("companyCity", isPh ? (ph != null ? nonBlank(ph.getCity(), "") : "") : (c != null ? nonBlank(c.getCity(), "") : ""));
            m.put("investorName", invProf != null ? invProf.getInvestorName() : (inv != null ? inv.getFullName() : "Investor"));
            m.put("investorFirm", invProf != null ? nonBlank(invProf.getFirmName(), "") : "");
            m.put("investorVerified", invProf != null && invProf.isVerified());
            m.put("messagesCount", messageRepo.findByDealIdOrderByIdAsc(d.getId()).size());
            InvestmentRequest pairedReq = d.getInvestmentRequestId() != null ? requestRepo.findById(d.getInvestmentRequestId()).orElse(null) : null;
            m.putAll(complianceService.buildComplianceOverlay(pairedReq, d));
            return m;
        }).toList();
    }

    private Map<String, Object> toMarketplaceProjectMap(CastingProject p, CastingCompany c, InvestorProfile viewerProfile) {
        BigDecimal goal = p.getFundingGoal() != null ? p.getFundingGoal()
                : (p.getRequiredInvestmentAmount() != null ? p.getRequiredInvestmentAmount() : BigDecimal.ZERO);
        Map<String, Object> syn = buildSyndicateStats(p);
        BigDecimal raised = (BigDecimal) syn.get("amountRaised");
        int pct = (Integer) syn.get("fundingProgressPct");
        BigDecimal initialRaised = p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO;
        List<String> smartReasons = evaluateThesisMatch(p, viewerProfile);
        String viewerTier = viewerProfile != null ? refreshAndGetEffectiveTier(viewerProfile) : "FREE";
        boolean hasPaidNdaTier = "PRO".equals(viewerTier) || "ENTERPRISE".equals(viewerTier);
        boolean ndaSigned = hasPaidNdaTier && hasSignedNda(viewerProfile, p.getId());
        boolean unlocked = hasPaidNdaTier && ndaSigned;
        boolean projPromo = isActivePromotion(p.isPromoted(), p.getPromotionExpiryDate());
        boolean compPromo = c != null && isActivePromotion(c.isPromoted(), c.getPromotionExpiryDate());
        BigDecimal projectedRoi = extractRoiPercent(nonBlank(p.getExpectedReturns(), p.getEquityOrRevShareTerms()));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("projectId", p.getId());
        m.put("companyId", p.getCompanyId());
        m.put("companyName", hasPaidNdaTier ? (c != null ? c.getCompanyName() : nonBlank(p.getCastingCompanyName(), "Studio")) : ("Locked Studio #" + p.getCompanyId()));
        m.put("companyCity", hasPaidNdaTier ? (c != null ? nonBlank(c.getCity(), "") : nonBlank(p.getLocation(), "")) : "Locked");
        m.put("companyVerified", c != null && c.isVerifiedBadge());
        m.put("projectTitle", hasPaidNdaTier ? p.getProjectTitle() : ("Locked Project #" + p.getId()));
        m.put("projectType", nonBlank(p.getProjectType(), ""));
        m.put("genre", nonBlank(p.getGenre(), nonBlank(p.getProjectType(), "")));
        m.put("directorName", hasPaidNdaTier ? nonBlank(p.getDirectorName(), "") : "Locked");
        m.put("producerName", hasPaidNdaTier ? nonBlank(p.getProducerName(), "") : "Locked");
        m.put("projectLanguage", nonBlank(p.getProjectLanguage(), ""));
        m.put("storyline", unlocked ? nonBlank(p.getStoryline(), nonBlank(p.getProjectDetails(), "")) : "");
        m.put("logline", hasPaidNdaTier ? nonBlank(p.getLogline(), nonBlank(p.getProjectDetails(), "")) : "Take a subscription pass inside your dashboard to view full pitch & cast details.");
        m.put("productionStage", nonBlank(p.getProductionStage(), nonBlank(p.getProjectStage(), "")));
        m.put("expectedTimeline", nonBlank(p.getExpectedTimeline(), ""));
        m.put("totalEstimatedBudget", unlocked && p.getTotalEstimatedBudget() != null ? p.getTotalEstimatedBudget() : BigDecimal.ZERO);
        m.put("alreadyRaisedAmount", initialRaised);
        m.put("requiredInvestmentAmount", p.getRequiredInvestmentAmount() != null ? p.getRequiredInvestmentAmount() : goal);
        m.put("investmentPurpose", nonBlank(p.getInvestmentPurpose(), ""));
        m.put("fundingDeadline", p.getFundingDeadline() != null ? p.getFundingDeadline().toString() : "");
        m.put("investmentProposal", unlocked ? nonBlank(p.getInvestmentProposal(), "") : "");
        m.put("expectedReturns", unlocked
                ? nonBlank(p.getExpectedReturns(), nonBlank(p.getEquityOrRevShareTerms(), ""))
                : (hasPaidNdaTier ? "Sign NDA to reveal financial returns & projections" : "PRO / ENTERPRISE Required (NDA-Gated)"));
        m.put("projectedRoiPercent", projectedRoi != null ? projectedRoi : BigDecimal.ZERO);
        m.put("investmentVisibility", nonBlank(p.getInvestmentVisibility(), "PUBLIC"));
        m.put("fundraisingApprovalStatus", nonBlank(p.getFundraisingApprovalStatus(), "NOT_REQUIRED"));
        m.put("fundingGoal", goal);
        m.put("amountRaised", raised);
        m.put("fundingProgressPct", pct);
        m.put("coInvestorsCount", syn.get("coInvestorsCount"));
        m.put("remainingFundingGoal", syn.get("remainingFundingGoal"));
        m.put("isFullyFunded", syn.get("isFullyFunded"));
        m.put("readiness", buildProjectReadiness(p));
        m.put("isSmartMatch", !smartReasons.isEmpty());
        m.put("smartMatchReasons", smartReasons);
        m.put("equityOrRevShareTerms", unlocked ? nonBlank(p.getEquityOrRevShareTerms(), "") : "Confidential — NDA Protected");
        m.put("hasPitchDeck", notBlank(p.getPitchDeckUrl()));
        m.put("pitchDeckUrl", unlocked ? nonBlank(p.getPitchDeckUrl(), "") : "");
        m.put("projectPosterPath", hasPaidNdaTier ? nonBlank(p.getProjectPosterPath(), "") : "");
        m.put("tags", nonBlank(p.getTags(), ""));
        m.put("postedDate", p.getPostedDate() != null ? p.getPostedDate().toString() : "");
        m.put("budgetBreakdown", unlocked ? getProjectBudgetBreakdown(p.getId()) : List.of());
        m.put("ndaRequired", true);
        m.put("requiresPass", !hasPaidNdaTier);
        m.put("requiresUpgradeForNda", !hasPaidNdaTier);
        m.put("ndaSigned", ndaSigned);
        m.put("financialsUnlocked", unlocked);
        m.put("isPromoted", projPromo || compPromo);
        m.put("promoted", projPromo || compPromo);
        m.put("companyPromoted", compPromo);
        m.put("promotionExpiryDate", p.getPromotionExpiryDate() != null
                ? p.getPromotionExpiryDate().toString()
                : (c != null && c.getPromotionExpiryDate() != null ? c.getPromotionExpiryDate().toString() : ""));
        m.put("promotionPackageCode", nonBlank(p.getPromotionPackageCode(), c != null ? nonBlank(c.getPromotionPackageCode(), "") : ""));
        return m;
    }

    private Map<String, Object> toProfileMap(InvestorProfile p, UserAccount u) {
        String effectiveTier = refreshAndGetEffectiveTier(p);
        boolean verified = p.isVerified()
                || (u.getVerificationStatus() == VerificationStatus.APPROVED && !u.isSuspended())
                || !"FREE".equals(effectiveTier);
        boolean promoActive = isActivePromotion(p.isPromoted(), p.getPromotionExpiryDate());

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("userId", u.getId());
        m.put("email", u.getEmail());
        m.put("investorName", nonBlank(p.getInvestorName(), u.getFullName()));
        m.put("firmName", nonBlank(p.getFirmName(), ""));
        m.put("minTicketSize", p.getMinTicketSize() != null ? p.getMinTicketSize() : BigDecimal.ZERO);
        m.put("maxTicketSize", p.getMaxTicketSize() != null ? p.getMaxTicketSize() : BigDecimal.ZERO);
        m.put("preferredGenres", nonBlank(p.getPreferredGenres(), ""));
        m.put("preferredGenresList", p.getPreferredGenresList());
        m.put("investmentModel", nonBlank(p.getInvestmentModel(), "Equity"));
        m.put("bio", nonBlank(p.getBio(), ""));
        m.put("city", nonBlank(p.getCity(), ""));
        m.put("websiteUrl", nonBlank(p.getWebsiteUrl(), ""));
        m.put("verified", verified);
        m.put("isVerified", verified);
        m.put("verificationStatus", u.getVerificationStatus() != null ? u.getVerificationStatus().name() : VerificationStatus.PENDING.name());
        m.put("subscriptionTier", effectiveTier);
        m.put("subscriptionStatus", nonBlank(p.getSubscriptionStatus(), "ACTIVE"));
        m.put("razorpayOrderId", nonBlank(p.getRazorpayOrderId(), ""));
        m.put("razorpayPaymentId", nonBlank(p.getRazorpayPaymentId(), ""));
        m.put("planExpiryDate", p.getPlanExpiryDate() != null ? p.getPlanExpiryDate().toString() : "");
        m.put("monthlyRequestsUsed", p.getMonthlyRequestsUsed());
        m.put("monthlyRequestLimit", resolveInvestorMonthlyRequestLimit(effectiveTier));
        m.put("hasActivePass", !"FREE".equals(effectiveTier));
        m.put("requiresPass", "FREE".equals(effectiveTier));
        m.put("priorityLevel", resolvePriorityLevel(effectiveTier));
        m.put("isPromoted", promoActive);
        m.put("promoted", promoActive);
        m.put("promotionExpiryDate", p.getPromotionExpiryDate() != null ? p.getPromotionExpiryDate().toString() : "");
        m.put("promotionPackageCode", nonBlank(p.getPromotionPackageCode(), ""));
        m.put("ndaSignedProjects", parseSignedNdaList(p.getNdaSignedProjects()));
        m.put("panOrCin", nonBlank(p.getPanOrCin(), ""));
        m.put("investorType", nonBlank(p.getInvestorType(), ""));
        m.put("registeredBankName", nonBlank(p.getRegisteredBankName(), ""));
        m.put("registeredBankAccountLast4", nonBlank(p.getRegisteredBankAccountLast4(), ""));
        m.put("registeredBankIfsc", nonBlank(p.getRegisteredBankIfsc(), ""));
        m.put("kycStatus", nonBlank(p.getKycStatus(), "PENDING_REVIEW"));
        m.put("kycRemarks", nonBlank(p.getKycRemarks(), ""));
        m.put("kycReviewedBy", nonBlank(p.getKycReviewedBy(), ""));
        m.put("kycReviewedByAdminAt", p.getKycReviewedByAdminAt() != null ? p.getKycReviewedByAdminAt().toString() : "");
        PortalBridgeService.populateReferralFields(u, userAccountRepo, m);
        return m;
    }

    private Map<String, Object> toMessageMap(InvestmentDealMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("dealId", msg.getDealId());
        m.put("projectId", msg.getProjectId());
        m.put("senderUserId", msg.getSenderUserId());
        m.put("senderName", msg.getSenderName());
        m.put("senderRoleLabel", msg.getSenderRoleLabel());
        m.put("messageText", msg.getMessageText());
        m.put("createdAt", msg.getCreatedAt() != null ? msg.getCreatedAt().toString() : "");
        return m;
    }

    private Map<String, Object> toNotifMap(VendorNotification n) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", n.getId());
        m.put("title", n.getTitle());
        m.put("message", n.getMessage());
        m.put("type", nonBlank(n.getType(), ""));
        m.put("referenceId", n.getReferenceId());
        m.put("readFlag", n.isReadFlag());
        m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : "");
        return m;
    }

    // ==================== SUBSCRIPTIONS, PROMOTIONS, NDA, TRANCHES & TEAM ====================

    @Transactional
    public Map<String, Object> activateVerifiedInvestorSubscription(
            UserAccount investorUser,
            String tierRaw,
            String razorpayOrderId,
            String razorpayPaymentId,
            BigDecimal amountInr,
            int durationDays
    ) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String tier = "ENTERPRISE".equalsIgnoreCase(tierRaw) ? "ENTERPRISE" : "PRO";
        LocalDateTime now = LocalDateTime.now();
        profile.setSubscriptionTier(tier);
        profile.setSubscriptionStatus("ACTIVE");
        profile.setRazorpayOrderId(truncate(str(razorpayOrderId), 120));
        profile.setRazorpayPaymentId(truncate(str(razorpayPaymentId), 120));
        profile.setPlanExpiryDate(now.plusDays(Math.max(1, durationDays)));
        profile.setVerified(true);
        profile.setUpdatedAt(now);
        InvestorProfile saved = investorProfileRepo.save(profile);

        if (investorUser.getVerificationStatus() == VerificationStatus.PENDING) {
            investorUser.setVerificationStatus(VerificationStatus.APPROVED);
            userAccountRepo.save(investorUser);
        }

        vendorNotificationRepo.save(new VendorNotification(
                investorUser,
                "Investor " + tier + " Activated",
                "Payment " + razorpayPaymentId + " (₹" + (amountInr != null ? amountInr.toPlainString() : "0") + ") verified. Verified Investor badge & " + tier + " features unlocked.",
                "SUBSCRIPTION_UPGRADE",
                saved.getId()
        ));

        Map<String, Object> out = toProfileMap(saved, investorUser);
        out.put("subscription", buildSubscriptionSummary(saved));
        return out;
    }

    @Transactional
    public Map<String, Object> activateVerifiedPromotion(
            UserAccount user,
            CastingCompany company,
            String targetTypeRaw,
            Long projectId,
            String packageCode,
            int durationDays,
            String razorpayOrderId,
            String razorpayPaymentId,
            BigDecimal amountInr
    ) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiry = now.plusDays(Math.max(1, durationDays));
        String targetType = nonBlank(targetTypeRaw, "").toUpperCase(Locale.ROOT);
        if (targetType.isBlank()) {
            if (projectId != null && company != null) targetType = "CASTING_PROJECT";
            else if (company != null) targetType = "CASTING_COMPANY";
            else targetType = "INVESTOR";
        }

        if ("INVESTOR".equals(targetType) || (user != null && user.getRole() == UserRole.INVESTOR && company == null)) {
            if (user == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required for profile promotion.");
            }
            InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(user);
            profile.setPromoted(true);
            profile.setPromotionExpiryDate(expiry);
            profile.setPromotionPackageCode(packageCode);
            profile.setPromotionRazorpayOrderId(truncate(razorpayOrderId, 120));
            profile.setPromotionRazorpayPaymentId(truncate(razorpayPaymentId, 120));
            profile.setUpdatedAt(now);
            InvestorProfile saved = investorProfileRepo.save(profile);

            vendorNotificationRepo.save(new VendorNotification(
                    user,
                    "Featured Spotlight Activated (" + packageCode + ")",
                    "Your Investor profile is now Featured/Sponsored until " + expiry.toLocalDate() + " (Ref: " + razorpayPaymentId + ").",
                    "BRAND_PROMOTION",
                    saved.getId()
            ));

            Map<String, Object> res = new LinkedHashMap<>();
            res.put("targetType", "INVESTOR");
            res.put("isPromoted", true);
            res.put("promotionExpiryDate", expiry.toString());
            res.put("promotionPackageCode", packageCode);
            res.put("razorpayOrderId", razorpayOrderId);
            res.put("razorpayPaymentId", razorpayPaymentId);
            return res;
        }

        if ("PRODUCTION_PROJECT".equals(targetType) || ("PRODUCTION_HOUSE".equals(user != null && user.getRole() != null ? user.getRole().name() : "") && company == null)) {
            if (user == null || phRepo == null || prodProjectRepo == null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Production House session required for promotion.");
            }
            ProductionHouse ph = phRepo.findByUserAccountId(user.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production House profile not found."));
            if (projectId == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId is required for production project spotlight.");
            }
            ProductionProject p = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
            p.setPromotedForInvestors(true);
            p.setUpdatedAt(now);
            prodProjectRepo.save(p);
            notifyPhParties(ph,
                    "Featured Spotlight Activated (" + packageCode + ")",
                    "Your production project '" + p.getProjectTitle() + "' spotlight boost is live until " + expiry.toLocalDate() + ".",
                    "BRAND_PROMOTION", p.getId());
            Map<String, Object> res = new LinkedHashMap<>();
            res.put("targetType", "PRODUCTION_PROJECT");
            res.put("projectId", p.getId());
            res.put("productionHouseId", ph.getId());
            res.put("isPromoted", true);
            res.put("promotionExpiryDate", expiry.toString());
            res.put("promotionPackageCode", packageCode);
            res.put("razorpayOrderId", razorpayOrderId);
            res.put("razorpayPaymentId", razorpayPaymentId);
            return res;
        }

        if (company == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Casting studio session required for brand/project promotion.");
        }

        boolean promotedProject = false;
        if (projectId != null) {
            CastingProject project = projectRepo.findByIdAndCompanyId(projectId, company.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found for your casting company."));
            project.setPromoted(true);
            project.setPromotionExpiryDate(expiry);
            project.setPromotionPackageCode(packageCode);
            project.setPromotionRazorpayOrderId(truncate(razorpayOrderId, 120));
            project.setPromotionRazorpayPaymentId(truncate(razorpayPaymentId, 120));
            projectRepo.save(project);
            promotedProject = true;
        }

        if ("CASTING_COMPANY".equals(targetType) || !promotedProject) {
            company.setPromoted(true);
            company.setPromotionExpiryDate(expiry);
            company.setPromotionPackageCode(packageCode);
            company.setPromotionRazorpayOrderId(truncate(razorpayOrderId, 120));
            company.setPromotionRazorpayPaymentId(truncate(razorpayPaymentId, 120));
            companyRepo.save(company);
        }

        notifyCompanyParties(
                company,
                "Featured Spotlight Activated (" + packageCode + ")",
                "Your studio/project spotlight boost (₹" + (amountInr != null ? amountInr.toPlainString() : "0") + ") is live until " + expiry.toLocalDate() + ".",
                "BRAND_PROMOTION",
                projectId != null ? projectId : company.getId()
        );

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("targetType", promotedProject ? "CASTING_PROJECT" : "CASTING_COMPANY");
        res.put("projectId", projectId);
        res.put("companyId", company.getId());
        res.put("isPromoted", true);
        res.put("promotionExpiryDate", expiry.toString());
        res.put("promotionPackageCode", packageCode);
        res.put("razorpayOrderId", razorpayOrderId);
        res.put("razorpayPaymentId", razorpayPaymentId);
        return res;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCompanyPromotionStatus(CastingCompany company) {
        boolean active = isActivePromotion(company.isPromoted(), company.getPromotionExpiryDate());
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("companyId", company.getId());
        out.put("companyName", company.getCompanyName());
        out.put("isPromoted", active);
        out.put("promotionExpiryDate", company.getPromotionExpiryDate() != null ? company.getPromotionExpiryDate().toString() : "");
        out.put("promotionPackageCode", nonBlank(company.getPromotionPackageCode(), ""));
        return out;
    }

    @Transactional
    public Map<String, Object> signProjectNda(UserAccount investorUser, Long projectId, boolean accepted) {
        if (!accepted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You must accept the Digital NDA terms before proceeding.");
        }
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        String tier = refreshAndGetEffectiveTier(profile);
        if ("FREE".equals(tier)) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "NDA-gated Pitch Decks & Financial Breakdowns require PRO or ENTERPRISE subscription. Upgrade via Razorpay.");
        }
        if (prodProjectRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project repository unavailable.");
        }
        ProductionProject project = prodProjectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        ProductionHouse ph = project.getProductionHouse();

        addSignedNdaProject(profile, projectId);
        profile.setUpdatedAt(LocalDateTime.now());
        investorProfileRepo.save(profile);

        dealRepo.findByProductionProjectId(projectId).stream()
                .filter(d -> Objects.equals(d.getInvestorUserId(), investorUser.getId()))
                .forEach(deal -> {
                    deal.setNdaSigned(true);
                    deal.setNdaSignedAt(LocalDateTime.now());
                    if (Set.of("REQUEST_SENT", "UNDER_REVIEW", "INTEREST_EXPRESSED").contains(str(deal.getDealStage()).toUpperCase(Locale.ROOT))) {
                        deal.setDealStage("NDA_SIGNED");
                    }
                    deal.setUpdatedAt(LocalDateTime.now());
                    dealRepo.save(deal);
                    complianceService.syncRequestFromDealStage(deal, "NDA_SIGNED");
                });

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectId", projectId);
        out.put("ndaSigned", true);
        out.put("ndaSignedProjects", parseSignedNdaList(profile.getNdaSignedProjects()));
        out.put("project", toMarketplaceProductionProjectMap(project, ph, profile));
        return out;
    }

    @Transactional
    public Map<String, Object> getProjectPitchAndFinancials(UserAccount investorUser, Long projectId) {
        InvestorProfile profile = requirePaidInvestorPass(investorUser,
                "Take a subscription pass inside your dashboard to view full project pitch decks and financials.");
        if (prodProjectRepo == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found.");
        }
        ProductionProject project = prodProjectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Project not found."));
        return toMarketplaceProductionProjectMap(project, project.getProductionHouse(), profile);
    }

    @Transactional
    public List<Map<String, Object>> getDealTranches(UserAccount investorUser, Long dealId) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if (!"ENTERPRISE".equals(refreshAndGetEffectiveTier(profile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Milestone & Tranche Funding Tracker is an ENTERPRISE feature. Upgrade via Razorpay.");
        }
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        return parseTranches(deal.getTranchesJson(), deal.getCommittedAmount());
    }

    @Transactional
    public Map<String, Object> updateDealTranches(UserAccount investorUser, Long dealId, Map<String, Object> body) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if (!"ENTERPRISE".equals(refreshAndGetEffectiveTier(profile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Milestone & Tranche Funding Tracker is an ENTERPRISE feature. Upgrade via Razorpay.");
        }
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));

        List<Map<String, Object>> tranches = parseTranches(deal.getTranchesJson(), deal.getCommittedAmount());
        Object rawList = body.get("tranches");
        if (rawList instanceof List<?> incoming) {
            List<Map<String, Object>> normalized = new ArrayList<>();
            int idx = 1;
            for (Object item : incoming) {
                if (item instanceof Map<?, ?> map) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("trancheId", nonBlank(str(map.get("trancheId")), "TR-" + idx));
                    row.put("stage", nonBlank(str(map.get("stage")), "Pre-Production"));
                    row.put("title", nonBlank(str(map.get("title")), "Milestone " + idx));
                    BigDecimal amt = parseBigDecimal(map.get("amount"));
                    row.put("amount", amt != null ? amt : BigDecimal.ZERO);
                    String status = nonBlank(str(map.get("status")), "PENDING").toUpperCase(Locale.ROOT);
                    if (!Set.of("PENDING", "IN_PROGRESS", "PROOF_SUBMITTED", "RELEASE_APPROVED", "RELEASED").contains(status)) {
                        status = "PENDING";
                    }
                    row.put("status", status);
                    row.put("releaseDate", str(map.get("releaseDate")));
                    row.put("notes", truncate(str(map.get("notes")), 400));
                    if (map.containsKey("proofTitle")) row.put("proofTitle", str(map.get("proofTitle")));
                    if (map.containsKey("proofUrl")) row.put("proofUrl", str(map.get("proofUrl")));
                    if (map.containsKey("proofSubmittedAt")) row.put("proofSubmittedAt", str(map.get("proofSubmittedAt")));
                    if (map.containsKey("razorpayOrderId")) row.put("razorpayOrderId", str(map.get("razorpayOrderId")));
                    if (map.containsKey("razorpayPaymentId")) row.put("razorpayPaymentId", str(map.get("razorpayPaymentId")));
                    normalized.add(row);
                    idx++;
                }
            }
            tranches = normalized;
        } else {
            String trancheId = str(body.get("trancheId"));
            String stage = str(body.get("stage"));
            String nextStatus = nonBlank(str(body.get("status")), "RELEASED").toUpperCase(Locale.ROOT);
            if (!Set.of("PENDING", "IN_PROGRESS", "PROOF_SUBMITTED", "RELEASE_APPROVED", "RELEASED").contains(nextStatus)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported tranche status: " + nextStatus);
            }
            boolean updated = false;
            for (Map<String, Object> tr : tranches) {
                if ((!trancheId.isBlank() && trancheId.equalsIgnoreCase(str(tr.get("trancheId"))))
                        || (!stage.isBlank() && stage.equalsIgnoreCase(str(tr.get("stage"))))) {
                    tr.put("status", nextStatus);
                    if ("RELEASED".equals(nextStatus) && str(tr.get("releaseDate")).isBlank()) {
                        tr.put("releaseDate", java.time.LocalDate.now().toString());
                    } else if (body.containsKey("releaseDate")) {
                        tr.put("releaseDate", str(body.get("releaseDate")));
                    }
                    if (body.containsKey("notes")) tr.put("notes", truncate(str(body.get("notes")), 400));
                    BigDecimal newAmt = parseBigDecimal(body.get("amount"));
                    if (newAmt != null) tr.put("amount", newAmt);
                    updated = true;
                }
            }
            if (!updated && !stage.isBlank()) {
                Map<String, Object> extra = new LinkedHashMap<>();
                extra.put("trancheId", "TR-" + (tranches.size() + 1));
                extra.put("stage", stage);
                extra.put("title", nonBlank(str(body.get("title")), stage + " Tranche"));
                BigDecimal newAmt = parseBigDecimal(body.get("amount"));
                extra.put("amount", newAmt != null ? newAmt : BigDecimal.ZERO);
                extra.put("status", nextStatus);
                extra.put("releaseDate", "RELEASED".equals(nextStatus) ? java.time.LocalDate.now().toString() : str(body.get("releaseDate")));
                extra.put("notes", truncate(str(body.get("notes")), 400));
                tranches.add(extra);
            }
        }

        deal.setTranchesJson(writeJson(tranches));
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);

        if (saved.getProductionHouseId() != null && phRepo != null) {
            ProductionHouse ph = phRepo.findById(saved.getProductionHouseId()).orElse(null);
            notifyPhParties(ph, "Milestone Tranche Updated",
                    nonBlank(profile.getFirmName(), profile.getInvestorName()) + " updated funding tranches for Deal " + saved.getDealCode(),
                    "TRANCHE_UPDATE", saved.getId());
        } else {
            CastingCompany company = saved.getCastingCompanyId() != null ? companyRepo.findById(saved.getCastingCompanyId()).orElse(null) : null;
            notifyCompanyParties(company, "Milestone Tranche Updated",
                    nonBlank(profile.getFirmName(), profile.getInvestorName()) + " updated funding tranches for Deal " + saved.getDealCode(),
                    "TRANCHE_UPDATE", saved.getId());
        }

        return enrichDeals(List.of(saved)).get(0);
    }

    // ==================== TERM SHEET, MILESTONE PROOFS, SYNDICATE, READINESS & PAYOUT LEDGER ====================

    @Transactional
    public Map<String, Object> sendTermSheetAsCompany(CastingCompany company, Long dealId, Map<String, Object> body) {
        InvestmentDeal deal = dealRepo.findByIdAndCastingCompanyId(dealId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found for your casting studio."));

        String title = nonBlank(str(body.get("termSheetTitle")), "Co-Production & Equity Term Sheet");
        BigDecimal equityPct = parseBigDecimal(body.get("equityOrSharePercent"));
        String recoupment = nonBlank(str(body.get("recoupmentPriority")), "1st Priority Streaming & Theatrical Recoupment");
        String tsNotes = truncate(str(body.get("termSheetNotes")), 2000);
        BigDecimal proposedAmt = parseBigDecimal(body.get("committedAmount"));

        deal.setTermSheetTitle(truncate(title, 200));
        if (equityPct != null) deal.setEquityOrSharePercent(equityPct);
        deal.setRecoupmentPriority(truncate(recoupment, 120));
        if (!tsNotes.isBlank()) deal.setTermSheetNotes(tsNotes);
        if (proposedAmt != null && proposedAmt.compareTo(BigDecimal.ZERO) > 0 && deal.getCommittedAmount().compareTo(BigDecimal.ZERO) == 0) {
            deal.setCommittedAmount(proposedAmt);
        }
        String summaryTerms = title
                + (equityPct != null ? " (" + equityPct.stripTrailingZeros().toPlainString() + "% Share)" : "")
                + " • " + recoupment;
        deal.setAgreedTerms(truncate(summaryTerms, 1500));
        deal.setTermSheetStatus("SENT");
        deal.setTermSheetSentAt(LocalDateTime.now());
        if (!isFundedStage(deal.getDealStage())) {
            deal.setDealStage("TERM_SHEET");
        }
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);
        complianceService.syncRequestFromDealStage(saved, "TERM_SHEET_ISSUED");

        saveDealMessageInternal(saved, company.getId(), company.getCompanyName(), "Casting Studio",
                "Sent Digital Term Sheet: " + summaryTerms + (tsNotes.isBlank() ? "" : " — " + tsNotes));

        CastingProject proj = projectRepo.findById(saved.getProjectId()).orElse(null);
        userAccountRepo.findById(saved.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Digital Term Sheet Received: " + (proj != null ? proj.getProjectTitle() : saved.getDealCode()),
                company.getCompanyName() + " sent Term Sheet (" + summaryTerms + ") for review & e-signature.",
                "TERM_SHEET_SENT",
                saved.getId()
        )));

        return enrichDeals(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> signTermSheetAsInvestor(UserAccount investorUser, Long dealId, Map<String, Object> body) {
        requirePaidInvestorPass(investorUser, "Take a subscription pass inside your dashboard to sign term sheets.");
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        boolean accepted = !body.containsKey("accepted")
                || Boolean.TRUE.equals(body.get("accepted"))
                || "true".equalsIgnoreCase(str(body.get("accepted")));
        if (!accepted) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You must accept the Term Sheet terms before e-signing.");
        }
        String sigName = nonBlank(str(body.get("signatureName")), investorUser.getFullName());

        deal.setTermSheetStatus("SIGNED");
        deal.setTermSheetSignedBy(truncate(sigName, 150));
        deal.setTermSheetSignedAt(LocalDateTime.now());
        if (deal.getTermSheetSentAt() == null) deal.setTermSheetSentAt(LocalDateTime.now());
        if (str(deal.getTermSheetTitle()).isBlank()) deal.setTermSheetTitle("Investment Term Sheet");
        if (!isFundedStage(deal.getDealStage())) {
            deal.setDealStage("TERM_SHEET");
        }
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);
        complianceService.syncRequestFromDealStage(saved, "TERM_SHEET_ACCEPTED");

        saveDealMessageInternal(saved, investorUser.getId(), sigName, "Investor",
                "Digitally e-signed Term Sheet (" + nonBlank(saved.getTermSheetTitle(), "Investment Terms") + ") as '" + sigName + "'.");

        if (saved.getProductionHouseId() != null && phRepo != null) {
            ProductionHouse ph = phRepo.findById(saved.getProductionHouseId()).orElse(null);
            ProductionProject pp = (prodProjectRepo != null && saved.getProductionProjectId() != null)
                    ? prodProjectRepo.findById(saved.getProductionProjectId()).orElse(null) : null;
            notifyPhParties(ph,
                    "Term Sheet E-Signed: " + (pp != null ? pp.getProjectTitle() : saved.getDealCode()),
                    sigName + " digitally signed the Term Sheet for Deal " + saved.getDealCode() + ".",
                    "TERM_SHEET_SIGNED", saved.getId());
        } else {
            CastingCompany company = saved.getCastingCompanyId() != null ? companyRepo.findById(saved.getCastingCompanyId()).orElse(null) : null;
            CastingProject proj = projectRepo.findById(saved.getProjectId()).orElse(null);
            notifyCompanyParties(company,
                    "Term Sheet E-Signed: " + (proj != null ? proj.getProjectTitle() : saved.getDealCode()),
                    sigName + " digitally signed the Term Sheet for Deal " + saved.getDealCode() + ".",
                    "TERM_SHEET_SIGNED",
                    saved.getId());
        }

        return enrichDeals(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> submitTrancheProofAsCompany(CastingCompany company, Long dealId, String trancheId, Map<String, Object> body) {
        InvestmentDeal deal = dealRepo.findByIdAndCastingCompanyId(dealId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found for your casting studio."));

        String proofTitle = nonBlank(str(body.get("proofTitle")), "Production Milestone Proof");
        String proofUrl = truncate(str(body.get("proofUrl")), 500);
        String notes = truncate(str(body.get("notes")), 400);
        if (proofTitle.isBlank() && proofUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide milestone proof title or document URL.");
        }

        List<Map<String, Object>> tranches = parseTranches(deal.getTranchesJson(), deal.getCommittedAmount());
        Map<String, Object> target = null;
        for (Map<String, Object> tr : tranches) {
            if (trancheId.equalsIgnoreCase(str(tr.get("trancheId"))) || trancheId.equalsIgnoreCase(str(tr.get("stage")))) {
                target = tr;
                break;
            }
        }
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Milestone tranche not found: " + trancheId);
        }
        if (!"RELEASED".equalsIgnoreCase(str(target.get("status")))) {
            target.put("status", "PROOF_SUBMITTED");
        }
        target.put("proofTitle", truncate(proofTitle, 200));
        target.put("proofUrl", proofUrl);
        target.put("proofSubmittedBy", company.getCompanyName());
        target.put("proofSubmittedAt", java.time.LocalDate.now().toString());
        if (!notes.isBlank()) target.put("notes", notes);

        deal.setTranchesJson(writeJson(tranches));
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);

        final String trancheStage = str(target.get("stage"));
        saveDealMessageInternal(saved, company.getId(), company.getCompanyName(), "Casting Studio",
                "Submitted Milestone Proof for " + trancheStage + ": " + proofTitle + (proofUrl.isBlank() ? "" : " (" + proofUrl + ")"));

        userAccountRepo.findById(saved.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Milestone Proof Ready for Release (" + trancheStage + ")",
                company.getCompanyName() + " uploaded milestone proof '" + proofTitle + "' on Deal " + saved.getDealCode() + " for Razorpay tranche release.",
                "TRANCHE_PROOF_SUBMITTED",
                saved.getId()
        )));

        return enrichDeals(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> submitTrancheProofAsProductionHouse(ProductionHouse ph, Long dealId, String trancheId, Map<String, Object> body) {
        InvestmentDeal deal = dealRepo.findByIdAndProductionHouseId(dealId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found for your production house."));

        String proofTitle = nonBlank(str(body.get("proofTitle")), "Production Milestone Proof");
        String proofUrl = truncate(str(body.get("proofUrl")), 500);
        String notes = truncate(str(body.get("notes")), 400);
        if (proofTitle.isBlank() && proofUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide milestone proof title or document URL.");
        }

        List<Map<String, Object>> tranches = parseTranches(deal.getTranchesJson(), deal.getCommittedAmount());
        Map<String, Object> target = null;
        for (Map<String, Object> tr : tranches) {
            if (trancheId.equalsIgnoreCase(str(tr.get("trancheId"))) || trancheId.equalsIgnoreCase(str(tr.get("stage")))) {
                target = tr;
                break;
            }
        }
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Milestone tranche not found: " + trancheId);
        }
        if (!"RELEASED".equalsIgnoreCase(str(target.get("status")))) {
            target.put("status", "PROOF_SUBMITTED");
        }
        target.put("proofTitle", truncate(proofTitle, 200));
        target.put("proofUrl", proofUrl);
        target.put("proofSubmittedBy", ph.getCompanyName());
        target.put("proofSubmittedAt", java.time.LocalDate.now().toString());
        if (!notes.isBlank()) target.put("notes", notes);

        deal.setTranchesJson(writeJson(tranches));
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);

        final String trancheStage = str(target.get("stage"));
        saveDealMessageInternal(saved, ph.getId(), ph.getCompanyName(), "Production House",
                "Submitted Milestone Proof for " + trancheStage + ": " + proofTitle + (proofUrl.isBlank() ? "" : " (" + proofUrl + ")"));

        userAccountRepo.findById(saved.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "Milestone Proof Ready for Release (" + trancheStage + ")",
                ph.getCompanyName() + " uploaded milestone proof '" + proofTitle + "' on Deal " + saved.getDealCode() + " for Razorpay tranche release.",
                "TRANCHE_PROOF_SUBMITTED",
                saved.getId()
        )));

        return enrichDeals(List.of(saved)).get(0);
    }

    public BigDecimal resolveTrancheAmountForRazorpay(UserAccount investorUser, Long dealId, String trancheId) {
        if (investorUser == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required.");
        }
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        List<Map<String, Object>> tranches = parseTranches(deal.getTranchesJson(), deal.getCommittedAmount());
        for (Map<String, Object> tr : tranches) {
            if (trancheId.equalsIgnoreCase(str(tr.get("trancheId"))) || trancheId.equalsIgnoreCase(str(tr.get("stage")))) {
                BigDecimal amt = parseBigDecimal(tr.get("amount"));
                if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selected tranche amount must be greater than zero INR.");
                }
                return amt.setScale(2, RoundingMode.HALF_UP);
            }
        }
        throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tranche not found: " + trancheId);
    }

    @Transactional
    public Map<String, Object> releaseTrancheViaRazorpay(
            UserAccount investorUser,
            Long dealId,
            String trancheId,
            String razorpayOrderId,
            String razorpayPaymentId,
            BigDecimal paidInr
    ) {
        InvestmentDeal deal = dealRepo.findByIdAndInvestorUserId(dealId, investorUser.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        List<Map<String, Object>> tranches = parseTranches(deal.getTranchesJson(), deal.getCommittedAmount());
        Map<String, Object> target = null;
        for (Map<String, Object> tr : tranches) {
            if (trancheId.equalsIgnoreCase(str(tr.get("trancheId"))) || trancheId.equalsIgnoreCase(str(tr.get("stage")))) {
                target = tr;
                break;
            }
        }
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Tranche not found: " + trancheId);
        }
        target.put("status", "RELEASED");
        target.put("releaseDate", java.time.LocalDate.now().toString());
        target.put("razorpayOrderId", razorpayOrderId);
        target.put("razorpayPaymentId", razorpayPaymentId);
        target.put("notes", truncate("Released via Razorpay Ref " + razorpayPaymentId, 400));

        deal.setTranchesJson(writeJson(tranches));
        if (!isFundedStage(deal.getDealStage())) {
            deal.setDealStage("FUNDED");
        }
        if (deal.getCommittedAmount() == null || deal.getCommittedAmount().compareTo(BigDecimal.ZERO) <= 0) {
            BigDecimal sumTranches = tranches.stream()
                    .map(t -> parseBigDecimal(t.get("amount")))
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            deal.setCommittedAmount(sumTranches.compareTo(BigDecimal.ZERO) > 0 ? sumTranches : paidInr);
        }
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);
        if (saved.getProductionHouseId() != null) {
            recomputePhProjectAmountRaised(saved.getProductionProjectId() != null ? saved.getProductionProjectId() : saved.getProjectId());
        } else {
            recomputeProjectAmountRaised(saved.getProjectId());
        }

        String invDisplay = nonBlank(profile.getFirmName(), profile.getInvestorName());
        saveDealMessageInternal(saved, investorUser.getId(), invDisplay, "Investor",
                "Released Milestone Tranche " + target.get("trancheId") + " (" + target.get("stage") + ") — ₹" + paidInr.toPlainString() + " verified via Razorpay (" + razorpayPaymentId + ").");

        if (saved.getProductionHouseId() != null && phRepo != null) {
            ProductionHouse ph = phRepo.findById(saved.getProductionHouseId()).orElse(null);
            notifyPhParties(ph,
                    "Tranche Released via Razorpay (" + target.get("stage") + ")",
                    invDisplay + " released ₹" + paidInr.toPlainString() + " for Deal " + saved.getDealCode() + " (Ref: " + razorpayPaymentId + ").",
                    "TRANCHE_RELEASED",
                    saved.getId());
        } else {
            CastingCompany company = saved.getCastingCompanyId() != null ? companyRepo.findById(saved.getCastingCompanyId()).orElse(null) : null;
            notifyCompanyParties(company,
                    "Tranche Released via Razorpay (" + target.get("stage") + ")",
                    invDisplay + " released ₹" + paidInr.toPlainString() + " for Deal " + saved.getDealCode() + " (Ref: " + razorpayPaymentId + ").",
                    "TRANCHE_RELEASED",
                    saved.getId());
        }

        return enrichDeals(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> recordPayoutDistributionAsCompany(CastingCompany company, Long dealId, Map<String, Object> body) {
        InvestmentDeal deal = dealRepo.findByIdAndCastingCompanyId(dealId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found for your casting studio."));
        BigDecimal investorPayout = parseBigDecimal(body.get("investorPayoutInr"));
        if (investorPayout == null || investorPayout.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Investor payout amount must be greater than zero INR.");
        }
        BigDecimal gross = parseBigDecimal(body.get("grossCollectionInr"));
        if (gross == null || gross.compareTo(BigDecimal.ZERO) < 0) gross = investorPayout;
        String source = nonBlank(str(body.get("revenueSource")), "OTT_STREAMING").toUpperCase(Locale.ROOT);
        if (!Set.of("THEATRICAL", "OTT_STREAMING", "SATELLITE", "MUSIC_RIGHTS", "OTHER").contains(source)) {
            source = "OTHER";
        }
        java.time.LocalDate pDate = java.time.LocalDate.now();
        String dStr = str(body.get("payoutDate"));
        if (!dStr.isBlank()) {
            try { pDate = java.time.LocalDate.parse(dStr); } catch (Exception ignored) {}
        }

        InvestmentPayoutEntry entry = new InvestmentPayoutEntry();
        entry.setPayoutCode("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        entry.setDealId(deal.getId());
        entry.setProjectId(deal.getProjectId());
        entry.setCastingCompanyId(company.getId());
        entry.setInvestorUserId(deal.getInvestorUserId());
        entry.setRevenueSource(source);
        entry.setGrossCollectionInr(gross.setScale(2, RoundingMode.HALF_UP));
        entry.setInvestorPayoutInr(investorPayout.setScale(2, RoundingMode.HALF_UP));
        entry.setPayoutDate(pDate);
        entry.setStatus("PAID_OUT");
        entry.setReferenceNote(truncate(nonBlank(str(body.get("referenceNote")), source + " revenue recoupment distribution"), 120));
        entry.setCreatedAt(LocalDateTime.now());
        InvestmentPayoutEntry savedEntry = payoutRepo.save(entry);

        BigDecimal totalReturned = payoutRepo.findByDealIdOrderByPayoutDateDescIdDesc(deal.getId()).stream()
                .map(InvestmentPayoutEntry::getInvestorPayoutInr)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        deal.setActualReturnedAmount(totalReturned);
        deal.setUpdatedAt(LocalDateTime.now());
        dealRepo.save(deal);

        final String sourceLabel = source.replace("_", " ");
        saveDealMessageInternal(deal, company.getId(), company.getCompanyName(), "Casting Studio",
                "Recorded ROI Payout Distribution (" + source + "): ₹" + investorPayout.toPlainString() + " from gross collection ₹" + gross.toPlainString() + ".");

        CastingProject proj = projectRepo.findById(deal.getProjectId()).orElse(null);
        userAccountRepo.findById(deal.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv,
                "ROI Payout Distributed: ₹" + investorPayout.toPlainString(),
                company.getCompanyName() + " logged a " + sourceLabel + " ROI payout for '" + (proj != null ? proj.getProjectTitle() : deal.getDealCode()) + "'.",
                "ROI_PAYOUT",
                savedEntry.getId()
        )));

        Map<String, Object> res = toPayoutMap(savedEntry);
        res.put("dealActualReturnedAmount", totalReturned);
        return res;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyPayouts(CastingCompany company) {
        return payoutRepo.findByCastingCompanyIdOrderByPayoutDateDescIdDesc(company.getId()).stream()
                .map(this::toPayoutMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInvestorPayouts(UserAccount investorUser) {
        return payoutRepo.findByInvestorUserIdOrderByPayoutDateDescIdDesc(investorUser.getId()).stream()
                .map(this::toPayoutMap)
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> getTeamMembers(UserAccount investorUser) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if (!"ENTERPRISE".equals(refreshAndGetEffectiveTier(profile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Multi-member Team Access requires ENTERPRISE subscription. Upgrade via Razorpay.");
        }
        return parseTeamMembers(profile.getTeamMembersJson());
    }

    @Transactional
    public List<Map<String, Object>> addTeamMember(UserAccount investorUser, Map<String, Object> body) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if (!"ENTERPRISE".equals(refreshAndGetEffectiveTier(profile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Multi-member Team Access requires ENTERPRISE subscription. Upgrade via Razorpay.");
        }
        String name = str(body.get("name"));
        String email = str(body.get("email")).toLowerCase(Locale.ROOT);
        String role = nonBlank(str(body.get("role")), "Investment Analyst");
        if (name.isBlank() || email.isBlank() || !email.contains("@")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid member name and email are required.");
        }
        List<Map<String, Object>> members = new ArrayList<>(parseTeamMembers(profile.getTeamMembersJson()));
        int maxSeats = resolveInvestorTeamSeatsLimit(refreshAndGetEffectiveTier(profile));
        if (maxSeats >= 0 && members.size() >= maxSeats) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum " + maxSeats + " team seats allowed on your plan.");
        }
        boolean duplicate = members.stream().anyMatch(m -> email.equalsIgnoreCase(str(m.get("email"))));
        if (duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Team member email already added.");
        }
        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("memberId", "TM-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
        entry.put("name", truncate(name, 100));
        entry.put("email", truncate(email, 150));
        entry.put("role", truncate(role, 60));
        entry.put("status", "ACTIVE");
        entry.put("addedAt", java.time.LocalDate.now().toString());
        members.add(entry);
        profile.setTeamMembersJson(writeJson(members));
        profile.setUpdatedAt(LocalDateTime.now());
        investorProfileRepo.save(profile);
        return members;
    }

    @Transactional
    public List<Map<String, Object>> removeTeamMember(UserAccount investorUser, String memberId) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if (!"ENTERPRISE".equals(refreshAndGetEffectiveTier(profile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Multi-member Team Access requires ENTERPRISE subscription.");
        }
        List<Map<String, Object>> members = new ArrayList<>(parseTeamMembers(profile.getTeamMembersJson()));
        members.removeIf(m -> memberId.equalsIgnoreCase(str(m.get("memberId"))));
        profile.setTeamMembersJson(writeJson(members));
        profile.setUpdatedAt(LocalDateTime.now());
        investorProfileRepo.save(profile);
        return members;
    }

    private int resolveInvestorMonthlyRequestLimit(String tier) {
        String normalized = nonBlank(tier, "FREE").trim().toUpperCase(Locale.ROOT);
        if ("FREE".equals(normalized)) {
            return FREE_MONTHLY_REQUEST_LIMIT;
        }
        if (subscriptionPlanRepository != null) {
            Integer dbLimit = subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.INVESTOR, normalized)
                    .map(SubscriptionPlan::getUsageLimit)
                    .orElse(null);
            if (dbLimit != null) {
                return dbLimit < 0 ? -1 : dbLimit;
            }
        }
        return -1;
    }

    private int resolveInvestorTeamSeatsLimit(String tier) {
        String normalized = nonBlank(tier, "FREE").trim().toUpperCase(Locale.ROOT);
        if (subscriptionPlanRepository != null) {
            Integer dbLimit = subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.INVESTOR, normalized)
                    .map(SubscriptionPlan::getTeamAccountsLimit)
                    .orElse(null);
            if (dbLimit != null) {
                return dbLimit < 0 ? -1 : dbLimit;
            }
        }
        return "ENTERPRISE".equals(normalized) ? 10 : 1;
    }

    private Map<String, Object> buildSubscriptionSummary(InvestorProfile profile) {
        String tier = refreshAndGetEffectiveTier(profile);
        int limit = resolveInvestorMonthlyRequestLimit(tier);
        int maxSeats = resolveInvestorTeamSeatsLimit(tier);
        int used = profile.getMonthlyRequestsUsed();
        int remaining = limit < 0 ? -1 : Math.max(0, limit - used);

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("subscriptionTier", tier);
        m.put("subscriptionStatus", nonBlank(profile.getSubscriptionStatus(), "ACTIVE"));
        m.put("planExpiryDate", profile.getPlanExpiryDate() != null ? profile.getPlanExpiryDate().toString() : "");
        m.put("razorpayOrderId", nonBlank(profile.getRazorpayOrderId(), ""));
        m.put("razorpayPaymentId", nonBlank(profile.getRazorpayPaymentId(), ""));
        m.put("monthlyRequestsUsed", used);
        m.put("monthlyRequestLimit", limit);
        m.put("monthlyRequestsRemaining", remaining);
        m.put("maxTeamSeats", maxSeats);
        m.put("hasActivePass", !"FREE".equals(tier));
        m.put("requiresPass", "FREE".equals(tier));
        m.put("quotaReached", "FREE".equals(tier) || (limit >= 0 && used >= limit));
        m.put("isVerified", profile.isVerified());
        m.put("priorityLevel", resolvePriorityLevel(tier));
        m.put("canViewNdaPitchDecks", !"FREE".equals(tier));
        m.put("canUseAdvancedFilters", !"FREE".equals(tier));
        m.put("canDirectMessage", !"FREE".equals(tier));
        m.put("canTrackTranches", "ENTERPRISE".equals(tier));
        m.put("canViewPortfolioAnalytics", "ENTERPRISE".equals(tier));
        m.put("canManageTeam", "ENTERPRISE".equals(tier));
        m.put("isPromoted", isActivePromotion(profile.isPromoted(), profile.getPromotionExpiryDate()));
        m.put("promotionExpiryDate", profile.getPromotionExpiryDate() != null ? profile.getPromotionExpiryDate().toString() : "");
        m.put("promotionPackageCode", nonBlank(profile.getPromotionPackageCode(), ""));
        return m;
    }

    public InvestorProfile requirePaidInvestorPass(UserAccount investorUser, String message) {
        InvestorProfile profile = portalBridgeService.ensureInvestorProfileForUser(investorUser);
        if ("FREE".equals(refreshAndGetEffectiveTier(profile))) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    message != null ? message : "Take a subscription pass inside your dashboard to unlock projects and send requests.");
        }
        return profile;
    }

    private void redactLockedInvestorItem(Map<String, Object> m) {
        if (m == null) return;
        Object pid = m.get("projectId");
        Object cid = m.get("castingCompanyId");
        m.put("companyName", cid != null ? ("Locked Studio #" + cid) : "Locked Studio");
        m.put("companyCity", "Locked");
        m.put("companyLogoPath", "");
        m.put("projectTitle", pid != null ? ("Locked Project #" + pid) : "Locked Project");
        m.put("logline", "Take a subscription pass inside your dashboard to view full project pitch and details.");
        if (m.containsKey("pitchMessage")) m.put("pitchMessage", "Take a subscription pass to view pitch message.");
        if (m.containsKey("proposedTerms")) m.put("proposedTerms", "Confidential — Pass Required");
        if (m.containsKey("expectedReturns")) m.put("expectedReturns", "Pass Required");
        m.put("pitchDeckUrl", "");
        m.put("requiresPass", true);
    }

    private Map<String, Object> buildPortfolioAnalytics(
            String effectiveTier,
            List<InvestmentDeal> deals,
            List<Map<String, Object>> marketplace
    ) {
        Map<String, Object> out = new LinkedHashMap<>();
        boolean unlocked = "ENTERPRISE".equals(effectiveTier);
        out.put("unlocked", unlocked);
        if (!unlocked) {
            out.put("requiresTier", "ENTERPRISE");
            return out;
        }
        Map<String, Integer> stageDist = new LinkedHashMap<>();
        stageDist.put("Request Sent", 0);
        stageDist.put("Under Review", 0);
        stageDist.put("NDA Signed", 0);
        stageDist.put("Due Diligence", 0);
        stageDist.put("Funded", 0);

        Map<String, BigDecimal> genreCapital = new LinkedHashMap<>();
        Map<Long, String> genreByProjId = new HashMap<>();
        for (Map<String, Object> mp : marketplace) {
            Long pid = parseLong(mp.get("projectId"));
            if (pid != null) genreByProjId.put(pid, nonBlank(str(mp.get("genre")), "Feature Film"));
        }

        BigDecimal totalReleased = BigDecimal.ZERO;
        BigDecimal totalPendingTranche = BigDecimal.ZERO;
        BigDecimal weightedRoiSum = BigDecimal.ZERO;
        BigDecimal totalCommittedForRoi = BigDecimal.ZERO;

        for (InvestmentDeal d : deals) {
            String label = toPipelineLabel(d.getDealStage());
            stageDist.put(label, stageDist.getOrDefault(label, 0) + 1);

            BigDecimal amt = d.getCommittedAmount() != null ? d.getCommittedAmount() : BigDecimal.ZERO;
            if (amt.compareTo(BigDecimal.ZERO) > 0) {
                String g = genreByProjId.getOrDefault(d.getProjectId(), "Entertainment");
                genreCapital.put(g, genreCapital.getOrDefault(g, BigDecimal.ZERO).add(amt));
            }
            for (Map<String, Object> tr : parseTranches(d.getTranchesJson(), amt)) {
                BigDecimal tAmt = parseBigDecimal(tr.get("amount"));
                if (tAmt == null) tAmt = BigDecimal.ZERO;
                if ("RELEASED".equalsIgnoreCase(str(tr.get("status")))) {
                    totalReleased = totalReleased.add(tAmt);
                } else {
                    totalPendingTranche = totalPendingTranche.add(tAmt);
                }
            }
            BigDecimal roi = d.getProjectedRoiPercent();
            if (roi == null) {
                if (d.getProductionHouseId() != null && prodProjectRepo != null) {
                    ProductionProject pp = prodProjectRepo.findById(d.getProductionProjectId() != null ? d.getProductionProjectId() : d.getProjectId()).orElse(null);
                    if (pp != null) roi = extractRoiPercent(nonBlank(pp.getExpectedReturns(), pp.getProposedTerms()));
                } else if (d.getProjectId() != null) {
                    CastingProject p = projectRepo.findById(d.getProjectId()).orElse(null);
                    if (p != null) roi = extractRoiPercent(nonBlank(p.getExpectedReturns(), p.getEquityOrRevShareTerms()));
                }
            }
            if (roi != null && amt.compareTo(BigDecimal.ZERO) > 0) {
                weightedRoiSum = weightedRoiSum.add(amt.multiply(roi).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP));
                totalCommittedForRoi = totalCommittedForRoi.add(amt);
            }
        }
        BigDecimal avgRoiPct = totalCommittedForRoi.compareTo(BigDecimal.ZERO) > 0
                ? weightedRoiSum.multiply(BigDecimal.valueOf(100)).divide(totalCommittedForRoi, 1, RoundingMode.HALF_UP)
                : new BigDecimal("18.5");
        BigDecimal totalRealized = deals.stream()
                .map(d -> d.getActualReturnedAmount() != null ? d.getActualReturnedAmount() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalCommittedAll = deals.stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null)
                .map(InvestmentDeal::getCommittedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal realizedRoiPct = totalCommittedAll.compareTo(BigDecimal.ZERO) > 0
                ? totalRealized.multiply(BigDecimal.valueOf(100)).divide(totalCommittedAll, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        out.put("stageDistribution", stageDist);
        out.put("genreAllocation", genreCapital);
        out.put("tranchesReleasedAmount", totalReleased);
        out.put("tranchesPendingAmount", totalPendingTranche);
        out.put("projectedRoiPercent", avgRoiPct);
        out.put("projectedReturnAmount", weightedRoiSum);
        out.put("totalRealizedPayouts", totalRealized);
        out.put("realizedRoiPercent", realizedRoiPct);
        return out;
    }

    private String refreshAndGetEffectiveTier(InvestorProfile p) {
        String tier = nonBlank(p.getSubscriptionTier(), "FREE").toUpperCase(Locale.ROOT);
        if (("PRO".equals(tier) || "ENTERPRISE".equals(tier))
                && p.getPlanExpiryDate() != null
                && p.getPlanExpiryDate().isBefore(LocalDateTime.now())) {
            p.setSubscriptionTier("FREE");
            p.setSubscriptionStatus("EXPIRED");
            return "FREE";
        }
        if ("ENTERPRISE".equals(tier) || "PRO".equals(tier)) return tier;
        return "FREE";
    }

    private boolean resetMonthlyQuotaIfDue(InvestorProfile p) {
        LocalDateTime now = LocalDateTime.now();
        if (p.getMonthlyQuotaResetAt() == null) {
            p.setMonthlyQuotaResetAt(now.plusMonths(1));
            return true;
        }
        if (p.getMonthlyQuotaResetAt().isBefore(now)) {
            p.setMonthlyRequestsUsed(0);
            p.setMonthlyQuotaResetAt(now.plusMonths(1));
            return true;
        }
        return false;
    }

    private static boolean isFundedStage(String stage) {
        return stage != null && FUNDED_STAGES.contains(stage.trim().toUpperCase(Locale.ROOT));
    }

    private static String toPipelineLabel(String stage) {
        String s = str(stage).toUpperCase(Locale.ROOT);
        return switch (s) {
            case "REQUEST_SENT", "INTEREST_EXPRESSED" -> "Request Sent";
            case "UNDER_REVIEW" -> "Under Review";
            case "NDA_SIGNED" -> "NDA Signed";
            case "DUE_DILIGENCE", "TERM_SHEET" -> "Due Diligence";
            case "COMMITTED", "FUNDED" -> "Funded";
            default -> "Request Sent";
        };
    }

    private static String resolvePriorityLevel(String tier) {
        if ("ENTERPRISE".equalsIgnoreCase(tier)) return "VIP";
        if ("PRO".equalsIgnoreCase(tier)) return "HIGH";
        return "NORMAL";
    }

    private static int priorityWeight(String level) {
        String l = str(level).toUpperCase(Locale.ROOT);
        if ("VIP".equals(l) || "ENTERPRISE".equals(l)) return 3;
        if ("HIGH".equals(l) || "PRO".equals(l)) return 2;
        return 1;
    }

    private static int tierWeight(String tier) {
        String t = str(tier).toUpperCase(Locale.ROOT);
        if ("ENTERPRISE".equals(t)) return 3;
        if ("PRO".equals(t)) return 2;
        return 1;
    }

    private static boolean isActivePromotion(boolean flag, LocalDateTime expiry) {
        return flag && (expiry == null || expiry.isAfter(LocalDateTime.now()));
    }

    private static boolean isProjectOrCompanyPromoted(CastingProject p, CastingCompany c) {
        boolean proj = p != null && isActivePromotion(p.isPromoted(), p.getPromotionExpiryDate());
        boolean comp = c != null && isActivePromotion(c.isPromoted(), c.getPromotionExpiryDate());
        return proj || comp;
    }

    private static int compareDesc(java.time.LocalDate a, java.time.LocalDate b) {
        if (a == null && b == null) return 0;
        if (a == null) return 1;
        if (b == null) return -1;
        return b.compareTo(a);
    }

    private static BigDecimal extractRoiPercent(String text) {
        if (text == null || text.isBlank()) return null;
        Matcher matcher = PCT_PATTERN.matcher(text);
        if (matcher.find()) {
            try {
                return new BigDecimal(matcher.group(1));
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private List<Long> parseSignedNdaList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return JSON.readValue(raw, LIST_LONG_TYPE);
        } catch (Exception ignored) {
            return Arrays.stream(raw.split(","))
                    .map(String::trim)
                    .map(InvestorWorkspaceService::parseLong)
                    .filter(Objects::nonNull)
                    .distinct()
                    .toList();
        }
    }

    private boolean hasSignedNda(InvestorProfile profile, Long projectId) {
        if (profile == null || projectId == null) return false;
        return parseSignedNdaList(profile.getNdaSignedProjects()).contains(projectId);
    }

    private void addSignedNdaProject(InvestorProfile profile, Long projectId) {
        if (profile == null || projectId == null) return;
        LinkedHashSet<Long> set = new LinkedHashSet<>(parseSignedNdaList(profile.getNdaSignedProjects()));
        set.add(projectId);
        profile.setNdaSignedProjects(writeJson(new ArrayList<>(set)));
    }

    private String buildDefaultTranchesJson(BigDecimal committedAmount) {
        BigDecimal total = committedAmount != null && committedAmount.compareTo(BigDecimal.ZERO) > 0
                ? committedAmount : new BigDecimal("1000000");
        BigDecimal t1 = total.multiply(new BigDecimal("0.40")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal t2 = total.multiply(new BigDecimal("0.35")).setScale(0, RoundingMode.HALF_UP);
        BigDecimal t3 = total.subtract(t1).subtract(t2);

        List<Map<String, Object>> list = new ArrayList<>();
        list.add(trancheRow("TR-1", "Pre-Production", "Script Lock, Casting & Prep", t1, "RELEASED",
                java.time.LocalDate.now().toString(), "Initial tranche on deal commitment"));
        list.add(trancheRow("TR-2", "Filming", "Principal Photography Schedule", t2, "PENDING",
                "", "Releases on shooting commencement"));
        list.add(trancheRow("TR-3", "Post-Production", "Edit, VFX, DI & Master Delivery", t3, "PENDING",
                "", "Final completion tranche"));
        return writeJson(list);
    }

    private static Map<String, Object> trancheRow(
            String id, String stage, String title, BigDecimal amount, String status, String date, String notes
    ) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("trancheId", id);
        m.put("stage", stage);
        m.put("title", title);
        m.put("amount", amount);
        m.put("status", status);
        m.put("releaseDate", date);
        m.put("notes", notes);
        return m;
    }

    private List<Map<String, Object>> parseTranches(String rawJson, BigDecimal committedAmount) {
        if (rawJson != null && !rawJson.isBlank()) {
            try {
                return JSON.readValue(rawJson, LIST_MAP_TYPE);
            } catch (Exception ignored) {}
        }
        try {
            return JSON.readValue(buildDefaultTranchesJson(committedAmount), LIST_MAP_TYPE);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<Map<String, Object>> parseTeamMembers(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) return List.of();
        try {
            return JSON.readValue(rawJson, LIST_MAP_TYPE);
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private static String writeJson(Object obj) {
        try {
            return JSON.writeValueAsString(obj);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private Map<String, Object> buildSyndicateStats(CastingProject p) {
        BigDecimal goal = p.getFundingGoal() != null ? p.getFundingGoal()
                : (p.getRequiredInvestmentAmount() != null ? p.getRequiredInvestmentAmount() : BigDecimal.ZERO);
        List<InvestmentDeal> deals = dealRepo.findByProjectId(p.getId());
        BigDecimal dealRaised = deals.stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null)
                .map(InvestmentDeal::getCommittedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long coInvestorsCount = deals.stream()
                .filter(d -> isFundedStage(d.getDealStage()) && d.getCommittedAmount() != null && d.getCommittedAmount().compareTo(BigDecimal.ZERO) > 0)
                .map(InvestmentDeal::getInvestorUserId)
                .distinct()
                .count();
        BigDecimal initialRaised = p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO;
        BigDecimal raised = dealRaised.compareTo(BigDecimal.ZERO) > 0 ? dealRaised : initialRaised;
        int pct = goal.compareTo(BigDecimal.ZERO) > 0
                ? raised.multiply(BigDecimal.valueOf(100)).divide(goal, 0, RoundingMode.HALF_UP).min(BigDecimal.valueOf(100)).intValue()
                : 0;
        BigDecimal remaining = goal.compareTo(BigDecimal.ZERO) > 0 ? goal.subtract(raised).max(BigDecimal.ZERO) : BigDecimal.ZERO;
        boolean fullyFunded = goal.compareTo(BigDecimal.ZERO) > 0 && raised.compareTo(goal) >= 0;

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("amountRaised", raised);
        out.put("fundingProgressPct", pct);
        out.put("coInvestorsCount", coInvestorsCount);
        out.put("remainingFundingGoal", remaining);
        out.put("isFullyFunded", fullyFunded);
        return out;
    }

    private Map<String, Object> buildProjectReadiness(CastingProject p) {
        List<ProjectApplication> apps = projectAppRepo.findByProjectIdOrderByAppliedAtDesc(p.getId());
        long confirmedCast = apps.stream()
                .filter(a -> Set.of("CONFIRMED", "SELECTED", "OFFER_ACCEPTED", "CONTRACT_SIGNED")
                        .contains(str(a.getStatus()).toUpperCase(Locale.ROOT)))
                .count();
        long shortlisted = apps.stream()
                .filter(a -> Set.of("SHORTLISTED", "AUDITION_COMPLETED").contains(str(a.getStatus()).toUpperCase(Locale.ROOT)))
                .count();
        List<PromotionCampaign> camps = promoCampaignRepo.findByCastingCompanyIdOrderByIdDesc(p.getCompanyId()).stream()
                .filter(c -> Objects.equals(c.getProjectId(), p.getId())
                        || (notBlank(p.getProjectTitle()) && p.getProjectTitle().equalsIgnoreCase(str(c.getMovieTitle()))))
                .toList();
        Set<Long> campIds = camps.stream().map(PromotionCampaign::getId).collect(Collectors.toSet());
        List<InfluencerPromotionRequest> promoReqs = promoReqRepo.findByCastingCompanyIdOrderByIsBoostedDescIdDesc(p.getCompanyId()).stream()
                .filter(r -> !"DECLINED".equalsIgnoreCase(r.getStatus()))
                .filter(r -> (r.getCampaignId() != null && campIds.contains(r.getCampaignId()))
                        || (notBlank(p.getProjectTitle()) && p.getProjectTitle().equalsIgnoreCase(str(r.getMovieTitle()))))
                .toList();
        long totalReach = promoReqs.stream().mapToLong(r -> r.getPostReachViews() != null ? r.getPostReachViews() : 0L).sum();

        String label = (confirmedCast > 0 || !promoReqs.isEmpty())
                ? "Greenlit Traction"
                : (!apps.isEmpty() || !camps.isEmpty() ? "Casting & Promo Active" : "Freshly Approved");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("confirmedCastCount", confirmedCast);
        out.put("shortlistedCount", shortlisted);
        out.put("applicantsCount", apps.size());
        out.put("promoCampaignsCount", camps.size());
        out.put("activePromoRequestsCount", promoReqs.size());
        out.put("totalPromoReach", totalReach);
        out.put("directorAttached", notBlank(p.getDirectorName()));
        out.put("readinessLabel", label);
        return out;
    }

    private List<String> evaluateThesisMatch(CastingProject project, InvestorProfile prof) {
        if (project == null || prof == null) return List.of();
        List<String> reasons = new ArrayList<>();
        List<String> invGenres = prof.getPreferredGenresList();
        if (!invGenres.isEmpty()) {
            String pHay = (nonBlank(project.getGenre(), "") + " " + nonBlank(project.getProjectType(), "") + " " + nonBlank(project.getTags(), "")).toLowerCase(Locale.ROOT);
            for (String g : invGenres) {
                if (!g.isBlank() && pHay.contains(g.toLowerCase(Locale.ROOT))) {
                    reasons.add("Genre: " + g);
                    break;
                }
            }
        }
        BigDecimal goal = project.getFundingGoal() != null ? project.getFundingGoal() : project.getRequiredInvestmentAmount();
        BigDecimal minT = prof.getMinTicketSize() != null ? prof.getMinTicketSize() : BigDecimal.ZERO;
        BigDecimal maxT = prof.getMaxTicketSize() != null ? prof.getMaxTicketSize() : BigDecimal.ZERO;
        if (goal != null && goal.compareTo(BigDecimal.ZERO) > 0) {
            boolean minOk = minT.compareTo(BigDecimal.ZERO) <= 0 || goal.compareTo(minT) >= 0;
            boolean maxOk = maxT.compareTo(BigDecimal.ZERO) <= 0 || minT.compareTo(maxT) <= 0;
            if (minOk && maxOk && (minT.compareTo(BigDecimal.ZERO) > 0 || maxT.compareTo(BigDecimal.ZERO) > 0)) {
                reasons.add("Ticket Fit");
            }
        }
        String model = nonBlank(prof.getInvestmentModel(), "");
        String termsHay = (nonBlank(project.getEquityOrRevShareTerms(), "") + " " + nonBlank(project.getExpectedReturns(), "")).toLowerCase(Locale.ROOT);
        if (!model.isBlank() && termsHay.contains(model.toLowerCase(Locale.ROOT))) {
            reasons.add("Model: " + model);
        }
        return reasons;
    }

    public Map<String, Object> toPayoutMap(InvestmentPayoutEntry pe) {
        String projTitle;
        String compName;
        if (pe.getProductionHouseId() != null && prodProjectRepo != null && phRepo != null) {
            ProductionProject pp = prodProjectRepo.findById(pe.getProjectId()).orElse(null);
            ProductionHouse ph = phRepo.findById(pe.getProductionHouseId()).orElse(null);
            projTitle = pp != null ? pp.getProjectTitle() : "Project #" + pe.getProjectId();
            compName = ph != null ? ph.getCompanyName() : "Production House";
        } else {
            CastingProject p = projectRepo.findById(pe.getProjectId()).orElse(null);
            CastingCompany c = pe.getCastingCompanyId() != null ? companyRepo.findById(pe.getCastingCompanyId()).orElse(null) : null;
            projTitle = p != null ? p.getProjectTitle() : "Project #" + pe.getProjectId();
            compName = c != null ? c.getCompanyName() : "Production House";
        }
        UserAccount inv = userAccountRepo.findById(pe.getInvestorUserId()).orElse(null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", pe.getId());
        m.put("payoutCode", pe.getPayoutCode());
        m.put("dealId", pe.getDealId());
        m.put("projectId", pe.getProjectId());
        m.put("projectTitle", projTitle);
        m.put("companyName", compName);
        m.put("investorName", inv != null ? inv.getFullName() : "Investor");
        m.put("revenueSource", pe.getRevenueSource());
        m.put("grossCollectionInr", pe.getGrossCollectionInr());
        m.put("investorPayoutInr", pe.getInvestorPayoutInr());
        m.put("payoutDate", pe.getPayoutDate() != null ? pe.getPayoutDate().toString() : "");
        m.put("status", pe.getStatus());
        m.put("referenceNote", nonBlank(pe.getReferenceNote(), ""));
        return m;
    }

    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fallback) { return notBlank(v) ? v : fallback; }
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
