package com.example.demo.controller;

import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.service.CastingPortalBridgeService;
import com.example.demo.service.InvestorWorkspaceService;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/dashboard/investments")
public class CastingInvestmentController {

    private final SessionAuthHelper authHelper;
    private final SessionAuthService sessionAuthService;
    private final CastingPortalBridgeService castingPortalBridgeService;
    private final InvestorWorkspaceService investorWorkspaceService;

    public CastingInvestmentController(
            SessionAuthHelper authHelper,
            SessionAuthService sessionAuthService,
            CastingPortalBridgeService castingPortalBridgeService,
            InvestorWorkspaceService investorWorkspaceService
    ) {
        this.authHelper = authHelper;
        this.sessionAuthService = sessionAuthService;
        this.castingPortalBridgeService = castingPortalBridgeService;
        this.investorWorkspaceService = investorWorkspaceService;
    }

    @GetMapping("/investors")
    public List<Map<String, Object>> browseInvestors(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String genre,
            @RequestParam(required = false) String investmentModel,
            @RequestParam(required = false) BigDecimal minTicket,
            @RequestParam(required = false) BigDecimal maxTicket,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session, false);
        List<Map<String, Object>> list = investorWorkspaceService.browseInvestors(q, genre, investmentModel, minTicket, maxTicket);
        if (!authHelper.hasActivePass(company)) {
            return list.stream().map(authHelper::redactLockedTalentMap).toList();
        }
        return list;
    }

    @GetMapping("/requests")
    public List<Map<String, Object>> myOutgoingRequests(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.listCompanyRequests(company);
    }

    @PostMapping("/requests")
    public ResponseEntity<Map<String, Object>> sendDirectPitch(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investorWorkspaceService.sendDirectPitch(company, body));
    }

    @PostMapping("/requests/{id}/respond")
    public Map<String, Object> respondToIncomingRequest(
            @PathVariable("id") Long id,
            @RequestBody Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return investorWorkspaceService.respondToCompanyIncomingRequest(company, id, body.get("action"), body.get("note"));
    }

    @GetMapping("/deals")
    public List<Map<String, Object>> myProjectDeals(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.listCompanyDeals(company);
    }

    @GetMapping("/deals/{dealId}/messages")
    public List<Map<String, Object>> dealMessages(
            @PathVariable("dealId") Long dealId,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.listDealMessagesForCompany(company, dealId);
    }

    @PostMapping("/deals/{dealId}/messages")
    public Map<String, Object> postDealMessage(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, String> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return investorWorkspaceService.postDealMessageAsCompany(company, dealId, body.get("messageText"));
    }

    @PostMapping("/deals/{dealId}/term-sheet")
    public Map<String, Object> sendTermSheet(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return investorWorkspaceService.sendTermSheetAsCompany(company, dealId, body);
    }

    @PostMapping("/deals/{dealId}/tranches/{trancheId}/submit-proof")
    public Map<String, Object> submitTrancheProof(
            @PathVariable("dealId") Long dealId,
            @PathVariable("trancheId") String trancheId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return investorWorkspaceService.submitTrancheProofAsCompany(company, dealId, trancheId, body);
    }

    @GetMapping("/payouts")
    public List<Map<String, Object>> listPayouts(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.listCompanyPayouts(company);
    }

    @PostMapping("/deals/{dealId}/payouts")
    public ResponseEntity<Map<String, Object>> recordPayoutDistribution(
            @PathVariable("dealId") Long dealId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investorWorkspaceService.recordPayoutDistributionAsCompany(company, dealId, body));
    }

    @GetMapping("/fundraising-requests")
    public List<Map<String, Object>> listFundraisingRequests(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.listCompanyFundraisingRequests(company);
    }

    @PostMapping("/fundraising-requests")
    public ResponseEntity<Map<String, Object>> submitFundraisingRequest(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(investorWorkspaceService.submitFundraisingRequest(company, body));
    }

    @GetMapping("/promotion-status")
    public Map<String, Object> promotionStatus(HttpServletRequest request, HttpSession session) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.getCompanyPromotionStatus(company);
    }

    @GetMapping("/projects/{projectId}/budget-breakdown")
    public Map<String, Object> projectBudgetBreakdown(
            @PathVariable("projectId") Long projectId,
            HttpServletRequest request,
            HttpSession session
    ) {
        CastingCompany company = requireCastingCompany(request, session, false);
        return investorWorkspaceService.getCompanyProjectBudgetSummary(company, projectId);
    }

    private CastingCompany requireCastingCompany(HttpServletRequest request, HttpSession session) {
        return requireCastingCompany(request, session, true);
    }

    private CastingCompany requireCastingCompany(HttpServletRequest request, HttpSession session, boolean requirePaidPass) {
        CastingCompany c;
        if (session != null && SessionAuthHelper.ROLE_COMPANY.equals(session.getAttribute(SessionAuthHelper.SESSION_ROLE))) {
            c = requirePaidPass ? authHelper.requirePaidDashboardCompany(session) : authHelper.requireDashboardCompany(session);
            authHelper.requireTeamPermission(session, "INVESTOR_MODULE");
            return c;
        }
        UserAccount castingUser = sessionAuthService.requireUser(request, UserRole.CASTING);
        c = castingPortalBridgeService.resolveOrCreateCastingCompany(castingUser);
        if (requirePaidPass) {
            authHelper.assertActivePass(c);
        }
        return c;
    }
}
