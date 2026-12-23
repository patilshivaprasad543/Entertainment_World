package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class ProductionHouseFundraisingService {

    private final ProductionProjectRepository prodProjectRepo;
    private final FundraisingRequestRepository fundraisingRepo;
    private final InvestmentRequestRepository requestRepo;
    private final InvestmentDealRepository dealRepo;
    private final InvestmentDealMessageRepository dealMsgRepo;
    private final InvestmentPayoutRepository payoutRepo;
    private final UserAccountRepository userAccountRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final InvestorWorkspaceService investorWorkspaceService;
    private final FundraisingComplianceService complianceService;

    public ProductionHouseFundraisingService(
            ProductionProjectRepository prodProjectRepo,
            FundraisingRequestRepository fundraisingRepo,
            InvestmentRequestRepository requestRepo,
            InvestmentDealRepository dealRepo,
            InvestmentDealMessageRepository dealMsgRepo,
            InvestmentPayoutRepository payoutRepo,
            UserAccountRepository userAccountRepo,
            VendorNotificationRepository vendorNotificationRepo,
            InvestorWorkspaceService investorWorkspaceService,
            FundraisingComplianceService complianceService
    ) {
        this.prodProjectRepo = prodProjectRepo;
        this.fundraisingRepo = fundraisingRepo;
        this.requestRepo = requestRepo;
        this.dealRepo = dealRepo;
        this.dealMsgRepo = dealMsgRepo;
        this.payoutRepo = payoutRepo;
        this.userAccountRepo = userAccountRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.investorWorkspaceService = investorWorkspaceService;
        this.complianceService = complianceService;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProjects(ProductionHouse ph) {
        return prodProjectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                .map(this::toProjectMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> createProject(ProductionHouse ph, Map<String, Object> body) {
        String title = str(body.get("projectTitle"));
        if (title.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project title is required.");
        ProductionProject p = new ProductionProject();
        p.setProductionHouse(ph);
        applyProjectFields(p, body, true);
        p.setFundraisingApprovalStatus("DRAFT");
        p.setOpenForInvestment(false);
        p.setStatus("ACTIVE");
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        ProductionProject saved = prodProjectRepo.save(p);

        boolean submitFr = Boolean.parseBoolean(str(body.get("submitFundraisingRequest")));
        BigDecimal reqAmt = parseBigDecimal(body.get("requiredInvestmentAmount"));
        if (reqAmt == null) reqAmt = saved.getFundingGoal();
        if (submitFr && reqAmt != null && reqAmt.compareTo(BigDecimal.ZERO) > 0) {
            Map<String, Object> frBody = new LinkedHashMap<>(body);
            frBody.put("projectId", saved.getId());
            frBody.put("requiredInvestmentAmount", reqAmt);
            submitFundraisingRequest(ph, frBody);
            saved = prodProjectRepo.findById(saved.getId()).orElse(saved);
        }
        return toProjectMap(saved);
    }

    @Transactional
    public Map<String, Object> updateProject(ProductionHouse ph, Long projectId, Map<String, Object> body) {
        ProductionProject p = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
        applyProjectFields(p, body, false);
        p.setUpdatedAt(LocalDateTime.now());
        return toProjectMap(prodProjectRepo.save(p));
    }

    @Transactional
    public Map<String, Object> updateProjectStatus(ProductionHouse ph, Long projectId, String nextStatusRaw) {
        ProductionProject p = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
        String next = nonBlank(str(nextStatusRaw), "ACTIVE").toUpperCase(Locale.ROOT);
        if (!Set.of("ACTIVE", "PAUSED", "CLOSED", "COMPLETED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be ACTIVE, PAUSED, CLOSED, or COMPLETED.");
        }
        p.setStatus(next);
        p.setUpdatedAt(LocalDateTime.now());
        return toProjectMap(prodProjectRepo.save(p));
    }

    @Transactional
    public Map<String, Object> deleteProject(ProductionHouse ph, Long projectId) {
        ProductionProject p = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
        prodProjectRepo.delete(p);
        return Map.of("deleted", true, "id", projectId);
    }

    private void applyProjectFields(ProductionProject p, Map<String, Object> body, boolean isCreate) {
        if (isCreate || notBlank(str(body.get("projectTitle")))) p.setProjectTitle(str(body.get("projectTitle")));
        if (isCreate || body.containsKey("projectType")) p.setProjectType(nonBlank(str(body.get("projectType")), "Feature Film"));
        if (isCreate || body.containsKey("genre")) p.setGenre(nonBlank(str(body.get("genre")), "Drama"));
        if (isCreate || body.containsKey("projectLanguage")) p.setProjectLanguage(nonBlank(str(body.get("projectLanguage")), "Hindi"));
        if (isCreate || body.containsKey("productionStage")) p.setProductionStage(nonBlank(str(body.get("productionStage")), "Pre-production"));
        if (isCreate || body.containsKey("directorName")) p.setDirectorName(truncate(str(body.get("directorName")), 120));
        if (isCreate || body.containsKey("producerName")) p.setProducerName(truncate(str(body.get("producerName")), 120));
        if (isCreate || body.containsKey("expectedTimeline")) p.setExpectedTimeline(truncate(str(body.get("expectedTimeline")), 160));
        if (isCreate || body.containsKey("logline")) p.setLogline(str(body.get("logline")));
        if (isCreate || body.containsKey("projectDetails")) p.setProjectDetails(str(body.get("projectDetails")));
        if (isCreate || notBlank(str(body.get("posterUrl")))) p.setPosterUrl(truncate(str(body.get("posterUrl")), 500));
        if (isCreate || body.containsKey("trailerUrl")) p.setTrailerUrl(truncate(str(body.get("trailerUrl")), 500));
        if (body.containsKey("totalEstimatedBudget")) {
            BigDecimal totalBudget = parseBigDecimal(body.get("totalEstimatedBudget"));
            if (totalBudget != null) p.setTotalEstimatedBudget(totalBudget);
        }
        if (body.containsKey("fundingGoal") || body.containsKey("requiredInvestmentAmount")) {
            BigDecimal goal = parseBigDecimal(body.get("fundingGoal") != null ? body.get("fundingGoal") : body.get("requiredInvestmentAmount"));
            if (goal != null) p.setFundingGoal(goal);
        }
        if (body.containsKey("alreadyRaisedAmount")) {
            BigDecimal raised = parseBigDecimal(body.get("alreadyRaisedAmount"));
            if (raised != null) p.setAlreadyRaisedAmount(raised);
        }
        String dl = str(body.get("fundingDeadline"));
        if (!dl.isBlank()) {
            try { p.setFundingDeadline(LocalDate.parse(dl)); } catch (Exception ignored) {}
        }
        String sd = str(body.get("shootingStartDate"));
        if (!sd.isBlank()) {
            try { p.setShootingStartDate(LocalDate.parse(sd)); } catch (Exception ignored) {}
        }
        if (isCreate || body.containsKey("expectedReturns")) p.setExpectedReturns(str(body.get("expectedReturns")));
        if (isCreate || body.containsKey("proposedTerms")) p.setProposedTerms(str(body.get("proposedTerms")));
        if (isCreate || body.containsKey("investmentProposal")) p.setInvestmentProposal(str(body.get("investmentProposal")));
        if (body.containsKey("openForBrandSponsorship")) {
            p.setOpenForBrandSponsorship(Boolean.parseBoolean(str(body.get("openForBrandSponsorship"))));
        }
        if (body.containsKey("sponsorshipTier")) {
            p.setSponsorshipTier(truncate(str(body.get("sponsorshipTier")), 80));
        }
        if (body.containsKey("sponsorshipTargetBudget")) {
            BigDecimal sb = parseBigDecimal(body.get("sponsorshipTargetBudget"));
            if (sb != null) p.setSponsorshipTargetBudget(sb);
        }
        if (body.containsKey("productPlacementOpportunity")) {
            p.setProductPlacementOpportunity(truncate(str(body.get("productPlacementOpportunity")), 1200));
        }
        if (body.containsKey("pitchedBrandId")) {
            p.setPitchedBrandId(parseLong(body.get("pitchedBrandId")));
        }
        if (body.containsKey("pitchedBrandName")) {
            p.setPitchedBrandName(truncate(str(body.get("pitchedBrandName")), 200));
        }
    }

    @Transactional
    public Map<String, Object> submitFundraisingRequest(ProductionHouse ph, Map<String, Object> body) {
        Long projectId = parseLong(body.get("projectId"));
        if (projectId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "projectId is required.");
        ProductionProject project = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));

        BigDecimal totalBudget = parseBigDecimal(body.get("totalProjectBudget"));
        if (totalBudget == null) totalBudget = project.getTotalEstimatedBudget();
        BigDecimal alreadyRaised = parseBigDecimal(body.get("alreadyRaisedAmount"));
        if (alreadyRaised == null) alreadyRaised = project.getAlreadyRaisedAmount() != null ? project.getAlreadyRaisedAmount() : BigDecimal.ZERO;
        BigDecimal requiredAmt = parseBigDecimal(body.get("requiredInvestmentAmount"));
        if (requiredAmt == null) requiredAmt = parseBigDecimal(body.get("fundingGoal"));
        if (requiredAmt == null) requiredAmt = project.getFundingGoal();
        if (requiredAmt == null || requiredAmt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Required investment amount must be greater than zero.");
        }

        String purpose = nonBlank(str(body.get("investmentPurpose")), "Film production & distribution");
        String proposal = nonBlank(str(body.get("investmentProposal")), nonBlank(project.getInvestmentProposal(), project.getLogline()));
        String expectedReturns = nonBlank(str(body.get("expectedReturns")), nonBlank(project.getExpectedReturns(), project.getProposedTerms()));
        String proposedTerms = nonBlank(str(body.get("proposedTerms")), nonBlank(expectedReturns, "Equity / Revenue Share"));
        String visibility = nonBlank(str(body.get("investmentVisibility")), "PUBLIC").toUpperCase(Locale.ROOT);
        if (!Set.of("PUBLIC", "INVITE_ONLY").contains(visibility)) visibility = "PUBLIC";

        LocalDate deadline = project.getFundingDeadline();
        String dlStr = str(body.get("fundingDeadline"));
        if (!dlStr.isBlank()) deadline = LocalDate.parse(dlStr);

        Long targetInvestorUserId = parseLong(body.get("targetInvestorUserId"));
        if (targetInvestorUserId != null) {
            userAccountRepo.findById(targetInvestorUserId)
                    .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Selected target investor account not found."));
        }

        project.setTotalEstimatedBudget(totalBudget);
        project.setAlreadyRaisedAmount(alreadyRaised);
        project.setFundingGoal(requiredAmt);
        project.setInvestmentProposal(proposal);
        project.setExpectedReturns(expectedReturns);
        project.setProposedTerms(proposedTerms);
        project.setFundingDeadline(deadline);
        project.setOpenForInvestment(false);
        project.setFundraisingApprovalStatus("PENDING_APPROVAL");
        project.setUpdatedAt(LocalDateTime.now());
        prodProjectRepo.save(project);

        FundraisingRequest fr = fundraisingRepo.findTopByProductionProjectIdOrderByIdDesc(project.getId())
                .filter(existing -> "PENDING_APPROVAL".equalsIgnoreCase(existing.getStatus()))
                .orElseGet(FundraisingRequest::new);
        fr.setProductionHouseId(ph.getId());
        fr.setProductionProjectId(project.getId());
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

        final BigDecimal reqAmtFinal = requiredAmt;
        userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.ADMIN)).forEach(admin ->
                vendorNotificationRepo.save(new VendorNotification(
                        admin,
                        "Fundraising Approval Needed: " + project.getProjectTitle(),
                        ph.getCompanyName() + " submitted a fundraising request for ₹" + reqAmtFinal.toPlainString() + ".",
                        "FUNDRAISING_APPROVAL",
                        saved.getId()
                )));
        investorWorkspaceService.notifyPhParties(ph,
                "Fundraising Request Submitted",
                "Fundraising request for '" + project.getProjectTitle() + "' (₹" + requiredAmt.toPlainString() + ") is pending Admin approval.",
                "FUNDRAISING_SUBMITTED", saved.getId());

        return investorWorkspaceService.toFundraisingRequestMap(saved);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listFundraisingRequests(ProductionHouse ph) {
        return fundraisingRepo.findByProductionHouseIdOrderBySubmittedAtDescIdDesc(ph.getId()).stream()
                .map(investorWorkspaceService::toFundraisingRequestMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> sendDirectPitch(ProductionHouse ph, Map<String, Object> body) {
        Long projectId = parseLong(body.get("projectId"));
        Long investorUserId = parseLong(body.get("investorUserId"));
        BigDecimal askAmount = parseBigDecimal(body.get("askAmount"));
        String proposedTerms = str(body.get("proposedTerms"));
        String pitchMessage = str(body.get("pitchMessage"));
        if (projectId == null || investorUserId == null || askAmount == null || askAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid projectId, investorUserId, and positive askAmount are required.");
        }
        ProductionProject project = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
        if (!complianceService.isProductionHousePitchAllowed(ph.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Section 42 Pitch Profile certificates must be approved by Super Admin before sending requests to investors.");
        }
        if (!"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus()) || !project.isOpenForInvestment()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Fundraising request must be approved by Admin before pitching investors for this project.");
        }
        UserAccount investor = userAccountRepo.findById(investorUserId)
                .filter(u -> u.getRole() == UserRole.INVESTOR && !u.isSuspended())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target investor account not found."));

        InvestmentRequest req = new InvestmentRequest();
        req.setRequestCode("INV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        req.setProjectId(project.getId());
        req.setProductionProjectId(project.getId());
        req.setProductionHouseId(ph.getId());
        req.setInvestorUserId(investor.getId());
        req.setAskAmount(askAmount);
        req.setProposedTerms(truncate(proposedTerms, 1500));
        req.setPitchMessage(truncate(pitchMessage, 3000));
        req.setStatus("PENDING");
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        InvestmentRequest saved = requestRepo.save(req);

        vendorNotificationRepo.save(new VendorNotification(
                investor,
                "New Investment Pitch: " + project.getProjectTitle(),
                ph.getCompanyName() + " sent you a direct pitch requesting ₹" + askAmount.toPlainString() + ".",
                "COMPANY_PITCH",
                saved.getId()
        ));
        return investorWorkspaceService.enrichRequests(List.of(saved)).get(0);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listRequests(ProductionHouse ph) {
        return investorWorkspaceService.enrichRequests(requestRepo.findByProductionHouseIdOrderByIdDesc(ph.getId()));
    }

    @Transactional
    public Map<String, Object> respondToIncomingRequest(ProductionHouse ph, Long requestId, String actionRaw, String note) {
        InvestmentRequest req = requestRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investment request not found."));
        Long ppId = req.getProductionProjectId() != null ? req.getProductionProjectId() : req.getProjectId();
        ProductionProject project = prodProjectRepo.findById(ppId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Linked production project not found."));
        UserAccount investorUser = userAccountRepo.findById(req.getInvestorUserId()).orElse(null);
        String action = str(actionRaw).toUpperCase(Locale.ROOT);
        req.setInvestorResponseNote(truncate(str(note), 1500));
        req.setUpdatedAt(LocalDateTime.now());

        InvestmentDeal deal = null;
        switch (action) {
            case "ACCEPT", "ACCEPT_OPEN_DEAL_ROOM" -> {
                if (!complianceService.isProductionHousePitchAllowed(ph.getId())
                        || !"APPROVED".equalsIgnoreCase(project.getFundraisingApprovalStatus())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Both Section 42 Pitch Profile certificates and Fundraising Request must be approved by Super Admin before accepting investment deals.");
                }
                req.setStatus("ACCEPTED");
                deal = dealRepo.findByProductionProjectIdAndInvestorUserId(project.getId(), req.getInvestorUserId())
                        .orElseGet(() -> {
                            InvestmentDeal nd = new InvestmentDeal();
                            nd.setDealCode("DEAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                            nd.setProjectId(project.getId());
                            nd.setProductionProjectId(project.getId());
                            nd.setProductionHouseId(ph.getId());
                            nd.setInvestorUserId(req.getInvestorUserId());
                            nd.setInvestmentRequestId(req.getId());
                            nd.setDealStage("DUE_DILIGENCE");
                            nd.setCommittedAmount(BigDecimal.ZERO);
                            nd.setAgreedTerms(truncate(req.getProposedTerms(), 1500));
                            nd.setNotes(truncate(str(note), 2000));
                            nd.setCreatedAt(LocalDateTime.now());
                            nd.setUpdatedAt(LocalDateTime.now());
                            return nd;
                        });
                if (Set.of("REQUEST_SENT", "UNDER_REVIEW", "INTEREST_EXPRESSED").contains(str(deal.getDealStage()).toUpperCase(Locale.ROOT))) {
                    deal.setDealStage("DUE_DILIGENCE");
                }
                if (deal.getInvestmentRequestId() == null) deal.setInvestmentRequestId(req.getId());
                if (notBlank(note)) deal.setNotes(truncate(note, 2000));
                deal.setUpdatedAt(LocalDateTime.now());
                deal = dealRepo.save(deal);
                if (notBlank(note)) saveDealMessage(deal, ph.getId(), ph.getCompanyName(), "Production House", note);
                if (investorUser != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            investorUser,
                            "Funding Request Accepted: " + project.getProjectTitle(),
                            ph.getCompanyName() + " accepted your funding request and moved '" + project.getProjectTitle() + "' to Due Diligence.",
                            "COMPANY_REQUEST_ACCEPTED", deal.getId()));
                }
            }
            case "REQUEST_INFO", "MORE_INFO", "MORE_INFO_REQUESTED" -> {
                req.setStatus("MORE_INFO_REQUESTED");
                if (investorUser != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            investorUser,
                            "Production House Requested More Details: " + project.getProjectTitle(),
                            ph.getCompanyName() + " requested additional info." + (notBlank(note) ? " Note: " + note : ""),
                            "COMPANY_REQUEST_INFO", req.getId()));
                }
            }
            case "DECLINE", "REJECT" -> {
                req.setStatus("DECLINED");
                if (investorUser != null) {
                    vendorNotificationRepo.save(new VendorNotification(
                            investorUser,
                            "Funding Request Declined: " + project.getProjectTitle(),
                            ph.getCompanyName() + " declined the funding request." + (notBlank(note) ? " Note: " + note : ""),
                            "COMPANY_REQUEST_DECLINED", req.getId()));
                }
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + actionRaw);
        }
        requestRepo.save(req);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("request", investorWorkspaceService.enrichRequests(List.of(req)).get(0));
        if (deal != null) out.put("deal", investorWorkspaceService.enrichDeals(List.of(deal)).get(0));
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDeals(ProductionHouse ph) {
        return investorWorkspaceService.enrichDeals(dealRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(ph.getId()));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listDealMessages(ProductionHouse ph, Long dealId) {
        InvestmentDeal deal = dealRepo.findByIdAndProductionHouseId(dealId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        return dealMsgRepo.findByDealIdOrderByIdAsc(deal.getId()).stream().map(this::toMsgMap).toList();
    }

    @Transactional
    public Map<String, Object> postDealMessage(ProductionHouse ph, Long dealId, String textRaw) {
        InvestmentDeal deal = dealRepo.findByIdAndProductionHouseId(dealId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        String text = str(textRaw);
        if (text.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required.");
        InvestmentDealMessage saved = saveDealMessage(deal, ph.getId(), ph.getCompanyName(), "Production House", text);
        userAccountRepo.findById(deal.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(
                new VendorNotification(inv, "New Deal Room Message", ph.getCompanyName() + ": " + truncate(text, 120), "DEAL_MESSAGE", deal.getId())));
        return toMsgMap(saved);
    }

    @Transactional
    public Map<String, Object> sendTermSheet(ProductionHouse ph, Long dealId, Map<String, Object> body) {
        InvestmentDeal deal = dealRepo.findByIdAndProductionHouseId(dealId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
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
        String summaryTerms = title + (equityPct != null ? " (" + equityPct.stripTrailingZeros().toPlainString() + "% Share)" : "") + " • " + recoupment;
        deal.setAgreedTerms(truncate(summaryTerms, 1500));
        deal.setTermSheetStatus("SENT");
        deal.setTermSheetSentAt(LocalDateTime.now());
        if (!Set.of("COMMITTED", "FUNDED").contains(str(deal.getDealStage()).toUpperCase(Locale.ROOT))) {
            deal.setDealStage("TERM_SHEET");
        }
        deal.setUpdatedAt(LocalDateTime.now());
        InvestmentDeal saved = dealRepo.save(deal);
        complianceService.syncRequestFromDealStage(saved, "TERM_SHEET_ISSUED");
        saveDealMessage(saved, ph.getId(), ph.getCompanyName(), "Production House",
                "Sent Digital Term Sheet: " + summaryTerms + (tsNotes.isBlank() ? "" : " — " + tsNotes));
        userAccountRepo.findById(saved.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv, "Digital Term Sheet Received: " + saved.getDealCode(),
                ph.getCompanyName() + " sent Term Sheet (" + summaryTerms + ") for review & e-signature.",
                "TERM_SHEET_SENT", saved.getId())));
        return investorWorkspaceService.enrichDeals(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> recordPayoutDistribution(ProductionHouse ph, Long dealId, Map<String, Object> body) {
        InvestmentDeal deal = dealRepo.findByIdAndProductionHouseId(dealId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        BigDecimal investorPayout = parseBigDecimal(body.get("investorPayoutInr"));
        if (investorPayout == null || investorPayout.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Investor payout amount must be greater than zero INR.");
        }
        BigDecimal gross = parseBigDecimal(body.get("grossCollectionInr"));
        if (gross == null || gross.compareTo(BigDecimal.ZERO) < 0) gross = investorPayout;
        String rawSource = nonBlank(str(body.get("revenueSource")), "OTT_STREAMING").toUpperCase(Locale.ROOT);
        final String source = Set.of("THEATRICAL", "OTT_STREAMING", "SATELLITE", "MUSIC_RIGHTS", "OTHER").contains(rawSource)
                ? rawSource : "OTHER";
        LocalDate pDate = LocalDate.now();
        if (!str(body.get("payoutDate")).isBlank()) {
            try { pDate = LocalDate.parse(str(body.get("payoutDate"))); } catch (Exception ignored) {}
        }

        InvestmentPayoutEntry entry = new InvestmentPayoutEntry();
        entry.setPayoutCode("PAY-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        entry.setDealId(deal.getId());
        entry.setProjectId(deal.getProductionProjectId() != null ? deal.getProductionProjectId() : deal.getProjectId());
        entry.setProductionHouseId(ph.getId());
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

        saveDealMessage(deal, ph.getId(), ph.getCompanyName(), "Production House",
                "Recorded ROI Payout Distribution (" + source + "): ₹" + investorPayout.toPlainString());
        userAccountRepo.findById(deal.getInvestorUserId()).ifPresent(inv -> vendorNotificationRepo.save(new VendorNotification(
                inv, "ROI Payout Distributed: ₹" + investorPayout.toPlainString(),
                ph.getCompanyName() + " logged a " + source.replace("_", " ") + " ROI payout.",
                "ROI_PAYOUT", savedEntry.getId())));

        Map<String, Object> res = investorWorkspaceService.toPayoutMap(savedEntry);
        res.put("dealActualReturnedAmount", totalReturned);
        return res;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPayouts(ProductionHouse ph) {
        return payoutRepo.findByProductionHouseIdOrderByPayoutDateDescIdDesc(ph.getId()).stream()
                .map(investorWorkspaceService::toPayoutMap)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getProjectBudgetBreakdown(ProductionHouse ph, Long projectId) {
        ProductionProject p = prodProjectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("projectId", p.getId());
        out.put("projectTitle", p.getProjectTitle());
        out.put("totalEstimatedBudget", p.getTotalEstimatedBudget() != null ? p.getTotalEstimatedBudget() : BigDecimal.ZERO);
        out.put("totalPlanned", p.getFundingGoal() != null ? p.getFundingGoal() : BigDecimal.ZERO);
        out.put("totalActualSpent", p.getAlreadyRaisedAmount() != null ? p.getAlreadyRaisedAmount() : BigDecimal.ZERO);
        out.put("items", List.of());
        return out;
    }

    private InvestmentDealMessage saveDealMessage(InvestmentDeal deal, Long senderId, String senderName, String roleLabel, String text) {
        InvestmentDealMessage m = new InvestmentDealMessage();
        m.setDealId(deal.getId());
        m.setProjectId(deal.getProductionProjectId() != null ? deal.getProductionProjectId() : deal.getProjectId());
        m.setSenderUserId(senderId);
        m.setSenderName(truncate(senderName, 150));
        m.setSenderRoleLabel(roleLabel);
        m.setMessageText(truncate(text, 2500));
        m.setCreatedAt(LocalDateTime.now());
        return dealMsgRepo.save(m);
    }

    private Map<String, Object> toMsgMap(InvestmentDealMessage msg) {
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

    private Map<String, Object> toProjectMap(ProductionProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("projectType", p.getProjectType());
        m.put("genre", p.getGenre());
        m.put("projectLanguage", p.getProjectLanguage());
        m.put("productionStage", p.getProductionStage());
        m.put("logline", p.getLogline());
        m.put("projectDetails", p.getProjectDetails());
        m.put("posterUrl", p.getPosterUrl());
        m.put("trailerUrl", p.getTrailerUrl());
        m.put("totalEstimatedBudget", p.getTotalEstimatedBudget());
        m.put("fundingGoal", p.getFundingGoal());
        m.put("alreadyRaisedAmount", p.getAlreadyRaisedAmount());
        m.put("fundingDeadline", p.getFundingDeadline() != null ? p.getFundingDeadline().toString() : "");
        m.put("expectedReturns", p.getExpectedReturns());
        m.put("proposedTerms", p.getProposedTerms());
        m.put("investmentProposal", p.getInvestmentProposal());
        m.put("fundraisingApprovalStatus", p.getFundraisingApprovalStatus());
        m.put("openForInvestment", p.isOpenForInvestment());
        m.put("promotedForInvestors", p.isPromotedForInvestors());
        m.put("openForBrandSponsorship", p.isOpenForBrandSponsorship());
        m.put("sponsorshipTier", p.getSponsorshipTier());
        m.put("sponsorshipTargetBudget", p.getSponsorshipTargetBudget());
        m.put("productPlacementOpportunity", p.getProductPlacementOpportunity());
        m.put("pitchedBrandId", p.getPitchedBrandId());
        m.put("pitchedBrandName", p.getPitchedBrandName());
        m.put("directorName", p.getDirectorName());
        m.put("producerName", p.getProducerName());
        m.put("shootingStartDate", p.getShootingStartDate() != null ? p.getShootingStartDate().toString() : "");
        m.put("expectedTimeline", p.getExpectedTimeline());
        m.put("status", nonBlank(p.getStatus(), "ACTIVE"));
        m.put("productionHouseName", p.getProductionHouse() != null ? p.getProductionHouse().getCompanyName() : "");
        m.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : "");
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
        try { return new BigDecimal(raw); } catch (NumberFormatException ex) { return null; }
    }
}
