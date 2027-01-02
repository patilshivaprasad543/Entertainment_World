package com.example.demo.controller;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.example.demo.service.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Strictly ADMIN-only sub-dashboard backend for the platform's Main Production House.
 * Includes full PH features (profile, movies, events, casting contacts, messages) plus
 * Investor Requests, Agreements (InvestmentDeal), Payments (InvestmentTransaction),
 * and Profit Sharing (InvestmentPayoutEntry).
 */
@RestController
@RequestMapping("/api/admin/main-ph")
public class AdminMainPhController {

    private final SessionAuthService sessionAuthService;
    private final MainProductionHouseService mainPhService;
    private final ProductionHouseRepository phRepo;
    private final ProductionProjectRepository projectRepo;
    private final InvestorConnectionService investorConnectionService;
    private final InvestmentDealRepository dealRepo;
    private final InvestmentTransactionRepository txRepo;
    private final InvestmentPayoutRepository payoutRepo;
    private final FaceRequestWorkflowService faceRequestService;
    private final FaceRequestRepository faceRequestRepo;
    private final UserAccountRepository userRepo;

    public AdminMainPhController(
            SessionAuthService sessionAuthService,
            MainProductionHouseService mainPhService,
            ProductionHouseRepository phRepo,
            ProductionProjectRepository projectRepo,
            InvestorConnectionService investorConnectionService,
            InvestmentDealRepository dealRepo,
            InvestmentTransactionRepository txRepo,
            InvestmentPayoutRepository payoutRepo,
            FaceRequestWorkflowService faceRequestService,
            FaceRequestRepository faceRequestRepo,
            UserAccountRepository userRepo
    ) {
        this.sessionAuthService = sessionAuthService;
        this.mainPhService = mainPhService;
        this.phRepo = phRepo;
        this.projectRepo = projectRepo;
        this.investorConnectionService = investorConnectionService;
        this.dealRepo = dealRepo;
        this.txRepo = txRepo;
        this.payoutRepo = payoutRepo;
        this.faceRequestService = faceRequestService;
        this.faceRequestRepo = faceRequestRepo;
        this.userRepo = userRepo;
    }

    private UserAccount requireAdmin(HttpServletRequest request) {
        return sessionAuthService.requireUser(request, UserRole.ADMIN);
    }

    private ProductionHouse requireMainPh(UserAccount admin) {
        return mainPhService.ensureMainProductionHouse(admin);
    }

    // ==================== OVERVIEW ====================

    @GetMapping("/overview")
    public Map<String, Object> overview(HttpServletRequest request) {
        UserAccount admin = requireAdmin(request);
        ProductionHouse ph = requireMainPh(admin);
        List<ProductionProject> projects = projectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId());
        List<Map<String, Object>> invConns = investorConnectionService.listForProductionHouse(ph);
        List<InvestmentDeal> deals = dealRepo.findAll().stream()
                .filter(d -> ph.getId().equals(d.getProductionHouseId()))
                .toList();
        List<InvestmentTransaction> txs = txRepo.findAll().stream()
                .filter(t -> ph.getId().equals(t.getProductionHouseId()))
                .toList();
        List<InvestmentPayoutEntry> payouts = payoutRepo.findAll().stream()
                .filter(p -> ph.getId().equals(p.getProductionHouseId()))
                .toList();

        BigDecimal totalPaid = txs.stream()
                .filter(t -> "CONFIRMED".equalsIgnoreCase(t.getStatus()))
                .map(t -> t.getAmountPaid() != null ? t.getAmountPaid() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal totalProfitShared = payouts.stream()
                .map(p -> p.getInvestorPayoutInr() != null ? p.getInvestorPayoutInr() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("mainProductionHouse", toPhMap(ph));
        out.put("projectsCount", projects.size());
        out.put("investorRequestsCount", invConns.size());
        out.put("agreementsCount", deals.size());
        out.put("paymentsCount", txs.size());
        out.put("totalConfirmedPaymentsInr", totalPaid);
        out.put("totalProfitSharedInr", totalProfitShared);
        return out;
    }

    // ==================== PROFILE ====================

    @GetMapping("/profile")
    public Map<String, Object> getProfile(HttpServletRequest request) {
        return toPhMap(requireMainPh(requireAdmin(request)));
    }

    @PutMapping("/profile")
    @Transactional
    public Map<String, Object> updateProfile(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        if (body.get("companyName") != null && !str(body.get("companyName")).isBlank()) {
            ph.setCompanyName(str(body.get("companyName")));
        }
        if (body.get("city") != null) ph.setCity(str(body.get("city")));
        if (body.get("state") != null) ph.setState(str(body.get("state")));
        if (body.get("phoneNumber") != null) ph.setPhoneNumber(str(body.get("phoneNumber")));
        if (body.get("officialEmail") != null) ph.setOfficialEmail(str(body.get("officialEmail")));
        if (body.get("registeredOfficeAddress") != null) ph.setRegisteredOfficeAddress(str(body.get("registeredOfficeAddress")));
        if (body.get("description") != null) ph.setDescription(str(body.get("description")));
        if (body.get("websiteUrl") != null) ph.setWebsiteUrl(str(body.get("websiteUrl")));
        ph.setMainProductionHouse(true);
        ph.setUpdatedAt(LocalDateTime.now());
        return toPhMap(phRepo.save(ph));
    }

    // ==================== MOVIES / PROJECTS ====================

    @GetMapping("/projects")
    public List<Map<String, Object>> listProjects(HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return projectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                .map(this::toProjectMap)
                .toList();
    }

    @PostMapping("/projects")
    @Transactional
    public ResponseEntity<Map<String, Object>> createProject(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        String title = str(body.get("projectTitle"));
        if (title.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectTitle is required");
        ProductionProject p = new ProductionProject();
        p.setProductionHouse(ph);
        p.setProjectTitle(title);
        p.setProjectType(nonBlank(body.get("projectType"), "Feature Film"));
        p.setGenre(nonBlank(body.get("genre"), "Drama"));
        p.setProjectLanguage(nonBlank(body.get("projectLanguage"), "Hindi"));
        p.setProductionStage(nonBlank(body.get("productionStage"), "Pre-production"));
        p.setLogline(str(body.get("logline")));
        p.setProjectDetails(str(body.get("projectDetails")));
        p.setTotalEstimatedBudget(dec(body.get("totalEstimatedBudget")));
        p.setFundingGoal(dec(body.get("fundingGoal")));
        p.setOpenForInvestment(Boolean.parseBoolean(str(body.get("openForInvestment"))));
        p.setFundraisingApprovalStatus("APPROVED");
        p.setStatus("ACTIVE");
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toProjectMap(projectRepo.save(p)));
    }

    // ==================== CASTING CONTACTS & EVENTS ====================

    @GetMapping("/casting-contacts")
    public List<Map<String, Object>> listCastingContacts(HttpServletRequest request) {
        UserAccount admin = requireAdmin(request);
        ProductionHouse ph = requireMainPh(admin);
        return faceRequestRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                .map(fr -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", fr.getId());
                    m.put("projectName", fr.getProjectName());
                    m.put("status", fr.getStatus());
                    m.put("createdAt", fr.getCreatedAt());
                    if (fr.getCastingCompany() != null) {
                        m.put("castingCompanyName", fr.getCastingCompany().getCompanyName());
                    }
                    return m;
                })
                .toList();
    }

    @GetMapping("/events")
    public List<Map<String, Object>> listMainPhEvents(HttpServletRequest request) {
        requireMainPh(requireAdmin(request));
        return List.of();
    }

    // ==================== INVESTOR REQUESTS & CHAT ====================

    @GetMapping("/investors")
    public List<Map<String, Object>> browseInvestors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) BigDecimal minTicket,
            @RequestParam(required = false) BigDecimal maxTicket,
            HttpServletRequest request
    ) {
        requireMainPh(requireAdmin(request));
        return investorConnectionService.browseVerifiedInvestors(q, genre, city, minTicket, maxTicket);
    }

    @GetMapping("/investor-requests")
    public List<Map<String, Object>> listInvestorRequests(HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return investorConnectionService.listForProductionHouse(ph);
    }

    @PostMapping("/investor-requests")
    public ResponseEntity<Map<String, Object>> sendInvestorRequest(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investorConnectionService.createPhToInvestorRequest(ph, body != null ? body : Map.of()));
    }

    @PostMapping("/investor-requests/{id}/respond")
    public Map<String, Object> respondInvestorRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return investorConnectionService.respondAsProductionHouse(
                ph, id, body != null ? body.get("action") : "", body != null ? body.get("note") : "");
    }

    @PostMapping("/investor-requests/{id}/complete")
    public Map<String, Object> completeInvestorRequest(@PathVariable("id") Long id, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return investorConnectionService.markCompleteAsProductionHouse(ph, id);
    }

    @GetMapping("/investor-requests/{id}/messages")
    public List<Map<String, Object>> listInvestorMessages(@PathVariable("id") Long id, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return investorConnectionService.listMessagesForPh(ph, id);
    }

    @PostMapping("/investor-requests/{id}/messages")
    public ResponseEntity<Map<String, Object>> postInvestorMessage(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request
    ) {
        UserAccount admin = requireAdmin(request);
        ProductionHouse ph = requireMainPh(admin);
        String text = body != null ? body.getOrDefault("messageText", body.get("body")) : "";
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investorConnectionService.postMessageAsPh(ph, admin, id, text));
    }

    // ==================== AGREEMENTS (InvestmentDeal) ====================

    @GetMapping("/agreements")
    public List<Map<String, Object>> listAgreements(HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return dealRepo.findAll().stream()
                .filter(d -> ph.getId().equals(d.getProductionHouseId()))
                .map(this::toDealMap)
                .toList();
    }

    @PostMapping("/agreements")
    @Transactional
    public ResponseEntity<Map<String, Object>> createAgreement(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        Long investorUserId = parseLong(body.get("investorUserId"));
        if (investorUserId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "investorUserId is required");
        UserAccount inv = userRepo.findById(investorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investor not found"));
        if (inv.getRole() != UserRole.INVESTOR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target user must be an Investor");
        }
        InvestmentDeal d = new InvestmentDeal();
        d.setDealCode("EW-MPH-" + System.currentTimeMillis());
        d.setProductionHouseId(ph.getId());
        d.setProductionProjectId(parseLong(body.get("productionProjectId")));
        d.setInvestorUserId(inv.getId());
        d.setTermSheetTitle(nonBlank(body.get("termSheetTitle"), "Investment Agreement"));
        d.setCommittedAmount(dec(body.get("committedAmount")));
        d.setEquityOrSharePercent(dec(body.get("equityOrSharePercent")));
        d.setAgreedTerms(str(body.get("agreedTerms")));
        d.setTermSheetStatus("SENT");
        d.setDealStage("TERM_SHEET");
        d.setTermSheetSentAt(LocalDateTime.now());
        d.setCreatedAt(LocalDateTime.now());
        d.setUpdatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDealMap(dealRepo.save(d)));
    }

    // ==================== PAYMENTS (InvestmentTransaction) ====================

    @GetMapping("/payments")
    public List<Map<String, Object>> listPayments(HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return txRepo.findAll().stream()
                .filter(t -> ph.getId().equals(t.getProductionHouseId()))
                .map(this::toTxMap)
                .toList();
    }

    @PostMapping("/payments")
    @Transactional
    public ResponseEntity<Map<String, Object>> recordPayment(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        Long investorUserId = parseLong(body.get("investorUserId"));
        if (investorUserId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "investorUserId is required");
        InvestmentTransaction tx = new InvestmentTransaction();
        tx.setProductionHouseId(ph.getId());
        tx.setDealId(parseLong(body.get("dealId")));
        tx.setInvestorUserId(investorUserId);
        tx.setProjectId(parseLong(body.get("projectId")));
        tx.setAmountPaid(dec(body.get("amountPaid")));
        tx.setTransactionReferenceUtr(nonBlank(body.get("transactionReferenceUtr"), "UTR-" + System.currentTimeMillis()));
        tx.setRemitterBankAccountLast4(nonBlank(body.get("remitterBankAccountLast4"), "0000"));
        tx.setRemitterIfsc(nonBlank(body.get("remitterIfsc"), "NA"));
        tx.setStatus(nonBlank(body.get("status"), "SUBMITTED").toUpperCase(Locale.ROOT));
        if ("CONFIRMED".equalsIgnoreCase(tx.getStatus())) tx.setConfirmedAt(LocalDateTime.now());
        tx.setCreatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toTxMap(txRepo.save(tx)));
    }

    @PostMapping("/payments/{id}/confirm")
    @Transactional
    public Map<String, Object> confirmPayment(@PathVariable("id") Long id, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        InvestmentTransaction tx = txRepo.findById(id)
                .filter(t -> ph.getId().equals(t.getProductionHouseId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found"));
        tx.setStatus("CONFIRMED");
        tx.setConfirmedAt(LocalDateTime.now());
        return toTxMap(txRepo.save(tx));
    }

    // ==================== PROFIT SHARING (InvestmentPayoutEntry) ====================

    @GetMapping("/profit-sharing")
    public List<Map<String, Object>> listProfitSharing(HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        return payoutRepo.findAll().stream()
                .filter(p -> ph.getId().equals(p.getProductionHouseId()))
                .map(this::toPayoutMap)
                .toList();
    }

    @PostMapping("/profit-sharing")
    @Transactional
    public ResponseEntity<Map<String, Object>> recordProfitShare(@RequestBody Map<String, Object> body, HttpServletRequest request) {
        ProductionHouse ph = requireMainPh(requireAdmin(request));
        Long dealId = parseLong(body.get("dealId"));
        Long investorUserId = parseLong(body.get("investorUserId"));
        if (dealId == null || investorUserId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dealId and investorUserId are required");
        }
        InvestmentPayoutEntry p = new InvestmentPayoutEntry();
        p.setPayoutCode("EW-PS-" + System.currentTimeMillis());
        p.setDealId(dealId);
        p.setProductionHouseId(ph.getId());
        p.setInvestorUserId(investorUserId);
        p.setProjectId(parseLong(body.get("projectId")));
        p.setRevenueSource(nonBlank(body.get("revenueSource"), "OTT_STREAMING"));
        p.setGrossCollectionInr(dec(body.get("grossCollectionInr")));
        p.setInvestorPayoutInr(dec(body.get("investorPayoutInr")));
        p.setPayoutDate(LocalDate.now());
        p.setStatus(nonBlank(body.get("status"), "PAID_OUT"));
        p.setReferenceNote(str(body.get("referenceNote")));
        p.setCreatedAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toPayoutMap(payoutRepo.save(p)));
    }

    // ==================== MAPPERS ====================

    private Map<String, Object> toPhMap(ProductionHouse ph) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ph.getId());
        m.put("companyName", ph.getCompanyName());
        m.put("companyType", ph.getCompanyType());
        m.put("city", ph.getCity());
        m.put("state", ph.getState());
        m.put("officialEmail", ph.getOfficialEmail());
        m.put("phoneNumber", ph.getPhoneNumber());
        m.put("registeredOfficeAddress", ph.getRegisteredOfficeAddress());
        m.put("description", ph.getDescription());
        m.put("websiteUrl", ph.getWebsiteUrl());
        m.put("mainProductionHouse", ph.isMainProductionHouse());
        m.put("verificationStatus", ph.getVerificationStatus());
        return m;
    }

    private Map<String, Object> toProjectMap(ProductionProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("projectType", p.getProjectType());
        m.put("genre", p.getGenre());
        m.put("projectLanguage", p.getProjectLanguage());
        m.put("productionStage", p.getProductionStage());
        m.put("logline", p.getLogline());
        m.put("totalEstimatedBudget", p.getTotalEstimatedBudget());
        m.put("fundingGoal", p.getFundingGoal());
        m.put("openForInvestment", p.isOpenForInvestment());
        m.put("status", p.getStatus());
        return m;
    }

    private Map<String, Object> toDealMap(InvestmentDeal d) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("dealCode", d.getDealCode());
        m.put("investorUserId", d.getInvestorUserId());
        m.put("productionProjectId", d.getProductionProjectId());
        m.put("termSheetTitle", d.getTermSheetTitle());
        m.put("committedAmount", d.getCommittedAmount());
        m.put("equityOrSharePercent", d.getEquityOrSharePercent());
        m.put("agreedTerms", d.getAgreedTerms());
        m.put("dealStage", d.getDealStage());
        m.put("termSheetStatus", d.getTermSheetStatus());
        m.put("createdAt", d.getCreatedAt());
        return m;
    }

    private Map<String, Object> toTxMap(InvestmentTransaction t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("dealId", t.getDealId());
        m.put("investorUserId", t.getInvestorUserId());
        m.put("amountPaid", t.getAmountPaid());
        m.put("transactionReferenceUtr", t.getTransactionReferenceUtr());
        m.put("status", t.getStatus());
        m.put("confirmedAt", t.getConfirmedAt());
        m.put("createdAt", t.getCreatedAt());
        return m;
    }

    private Map<String, Object> toPayoutMap(InvestmentPayoutEntry p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("payoutCode", p.getPayoutCode());
        m.put("dealId", p.getDealId());
        m.put("investorUserId", p.getInvestorUserId());
        m.put("revenueSource", p.getRevenueSource());
        m.put("grossCollectionInr", p.getGrossCollectionInr());
        m.put("investorPayoutInr", p.getInvestorPayoutInr());
        m.put("payoutDate", p.getPayoutDate());
        m.put("status", p.getStatus());
        m.put("referenceNote", p.getReferenceNote());
        return m;
    }

    private static String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private static String nonBlank(Object v, String fallback) {
        String s = str(v);
        return s.isEmpty() ? fallback : s;
    }
    private static Long parseLong(Object v) {
        String s = str(v);
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return null; }
    }
    private static BigDecimal dec(Object v) {
        String s = str(v);
        if (s.isEmpty()) return BigDecimal.ZERO;
        try { return new BigDecimal(s); } catch (NumberFormatException e) { return BigDecimal.ZERO; }
    }
}
