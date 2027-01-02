package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class InvestorConnectionService {

    private final InvestorConnectionRequestRepository reqRepo;
    private final InvestorMessageRepository msgRepo;
    private final InvestorProfileRepository investorProfileRepo;
    private final ProductionHouseRepository phRepo;
    private final ProductionProjectRepository projectRepo;
    private final UserAccountRepository userRepo;
    private final MainProductionHouseService mainPhService;

    public InvestorConnectionService(
            InvestorConnectionRequestRepository reqRepo,
            InvestorMessageRepository msgRepo,
            InvestorProfileRepository investorProfileRepo,
            ProductionHouseRepository phRepo,
            ProductionProjectRepository projectRepo,
            UserAccountRepository userRepo,
            MainProductionHouseService mainPhService
    ) {
        this.reqRepo = reqRepo;
        this.msgRepo = msgRepo;
        this.investorProfileRepo = investorProfileRepo;
        this.phRepo = phRepo;
        this.projectRepo = projectRepo;
        this.userRepo = userRepo;
        this.mainPhService = mainPhService;
    }

    // ==================== DIRECTORY (NO NDAs, NO ESCROW, NO PAYMENTS) ====================

    public List<Map<String, Object>> browseVerifiedProductionHousesAndProjects(String q, String genre, String stage) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String genreFilter = genre == null ? "" : genre.trim().toLowerCase(Locale.ROOT);
        String stageFilter = stage == null ? "" : stage.trim().toLowerCase(Locale.ROOT);

        // Investors can discover and connect ONLY with the Main Production House (owned by Admin).
        List<ProductionHouse> approvedHouses = mainPhService.findMainProductionHouse()
                .filter(ph -> !ph.isSuspended())
                .map(List::of)
                .orElseGet(List::of);

        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductionHouse ph : approvedHouses) {
            List<ProductionProject> projects = projectRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(ph.getId()).stream()
                    .filter(p -> !"CLOSED".equalsIgnoreCase(p.getStatus()))
                    .filter(p -> genreFilter.isEmpty() || (p.getGenre() != null && p.getGenre().toLowerCase(Locale.ROOT).contains(genreFilter)))
                    .filter(p -> stageFilter.isEmpty() || (p.getProductionStage() != null && p.getProductionStage().toLowerCase(Locale.ROOT).contains(stageFilter)))
                    .filter(p -> {
                        if (query.isEmpty()) return true;
                        String hay = (ph.getCompanyName() + " " + safe(ph.getCity()) + " " + safe(p.getProjectTitle()) + " " + safe(p.getGenre()) + " " + safe(p.getLogline())).toLowerCase(Locale.ROOT);
                        return hay.contains(query);
                    })
                    .toList();

            if (!projects.isEmpty()) {
                for (ProductionProject p : projects) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productionHouseId", ph.getId());
                    m.put("companyName", ph.getCompanyName());
                    m.put("city", ph.getCity());
                    m.put("state", ph.getState());
                    m.put("verified", true);
                    m.put("description", ph.getDescription());
                    m.put("logoUrl", ph.getLogoUrl());
                    m.put("projectId", p.getId());
                    m.put("projectTitle", p.getProjectTitle());
                    m.put("projectType", p.getProjectType());
                    m.put("genre", p.getGenre());
                    m.put("language", p.getProjectLanguage());
                    m.put("stage", p.getProductionStage());
                    m.put("estimatedBudget", p.getTotalEstimatedBudget());
                    m.put("shortPitchSummary", firstNonBlank(p.getLogline(), p.getProjectDetails(), ph.getDescription()));
                    m.put("posterUrl", p.getPosterUrl());
                    out.add(m);
                }
            } else if (genreFilter.isEmpty() && stageFilter.isEmpty()) {
                String hay = (ph.getCompanyName() + " " + safe(ph.getCity()) + " " + safe(ph.getDescription())).toLowerCase(Locale.ROOT);
                if (query.isEmpty() || hay.contains(query)) {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("productionHouseId", ph.getId());
                    m.put("companyName", ph.getCompanyName());
                    m.put("city", ph.getCity());
                    m.put("state", ph.getState());
                    m.put("verified", true);
                    m.put("description", ph.getDescription());
                    m.put("logoUrl", ph.getLogoUrl());
                    m.put("projectId", null);
                    m.put("projectTitle", null);
                    m.put("projectType", null);
                    m.put("genre", null);
                    m.put("language", null);
                    m.put("stage", null);
                    m.put("estimatedBudget", null);
                    m.put("shortPitchSummary", ph.getDescription());
                    m.put("posterUrl", null);
                    out.add(m);
                }
            }
        }
        return out;
    }

    public List<Map<String, Object>> browseVerifiedInvestors(String q, String genre, String city, BigDecimal minTicket, BigDecimal maxTicket) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        String genreFilter = genre == null ? "" : genre.trim().toLowerCase(Locale.ROOT);
        String cityFilter = city == null ? "" : city.trim().toLowerCase(Locale.ROOT);

        List<InvestorProfile> profiles = investorProfileRepo.findAllByOrderByIdDesc();
        List<Map<String, Object>> out = new ArrayList<>();
        for (InvestorProfile ip : profiles) {
            UserAccount ua = ip.getUserAccount();
            if (ua == null || ua.isSuspended()) continue;
            // Include verified investors (or accounts with APPROVED verificationStatus)
            boolean isVer = ip.isVerified() || (ua.getVerificationStatus() != null && ua.getVerificationStatus() == VerificationStatus.APPROVED);
            if (!isVer) continue;

            if (!genreFilter.isEmpty() && !safe(ip.getPreferredGenres()).toLowerCase(Locale.ROOT).contains(genreFilter)) continue;
            if (!cityFilter.isEmpty() && !safe(ip.getCity()).toLowerCase(Locale.ROOT).contains(cityFilter)) continue;
            if (minTicket != null && ip.getMaxTicketSize() != null && ip.getMaxTicketSize().compareTo(BigDecimal.ZERO) > 0 && ip.getMaxTicketSize().compareTo(minTicket) < 0) continue;
            if (maxTicket != null && ip.getMinTicketSize() != null && ip.getMinTicketSize().compareTo(maxTicket) > 0) continue;
            if (!query.isEmpty()) {
                String hay = (safe(ip.getInvestorName()) + " " + safe(ip.getFirmName()) + " " + safe(ip.getCity()) + " " + safe(ip.getPreferredGenres()) + " " + safe(ip.getBio())).toLowerCase(Locale.ROOT);
                if (!hay.contains(query)) continue;
            }

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("investorUserId", ua.getId());
            m.put("investorProfileId", ip.getId());
            m.put("investorName", firstNonBlank(ip.getInvestorName(), ua.getFullName()));
            m.put("firmName", ip.getFirmName());
            m.put("city", ip.getCity());
            m.put("minTicketSize", ip.getMinTicketSize());
            m.put("maxTicketSize", ip.getMaxTicketSize());
            m.put("preferredGenres", ip.getPreferredGenres());
            m.put("bio", ip.getBio());
            m.put("websiteUrl", ip.getWebsiteUrl());
            m.put("verified", true);
            out.add(m);
        }
        return out;
    }

    // ==================== CONNECTION REQUESTS ====================

    @Transactional
    public Map<String, Object> createInvestorToPhRequest(UserAccount investor, Map<String, Object> body) {
        Long phId = parseLong(body.get("productionHouseId"));
        if (phId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "productionHouseId is required");
        ProductionHouse ph = phRepo.findById(phId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production house not found"));
        if (!mainPhService.isMainProductionHouse(ph)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Investors can connect only with the Main Production House.");
        }

        Long projectId = parseLong(body.get("productionProjectId"));
        if (projectId != null) {
            ProductionProject proj = projectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project does not belong to this production house"));
            projectId = proj.getId();
        }

        InvestorConnectionRequest req = new InvestorConnectionRequest();
        req.setInvestorUserId(investor.getId());
        req.setProductionHouseId(ph.getId());
        req.setProductionProjectId(projectId);
        req.setDirection("INVESTOR_TO_PH");
        req.setStatus("REQUESTED");
        req.setMessage(trimTo(body.get("message"), 2000));
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        req = reqRepo.save(req);
        return toConnectionMap(req);
    }

    @Transactional
    public Map<String, Object> createPhToInvestorRequest(ProductionHouse ph, Map<String, Object> body) {
        mainPhService.assertMainProductionHouse(ph);
        Long investorUserId = parseLong(body.get("investorUserId"));
        if (investorUserId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "investorUserId is required");
        UserAccount inv = userRepo.findById(investorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Investor not found"));
        if (inv.getRole() != UserRole.INVESTOR) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Target user is not an Investor");
        }

        Long projectId = parseLong(body.get("productionProjectId"));
        if (projectId != null) {
            projectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project does not belong to your production house"));
        }

        InvestorConnectionRequest req = new InvestorConnectionRequest();
        req.setInvestorUserId(inv.getId());
        req.setProductionHouseId(ph.getId());
        req.setProductionProjectId(projectId);
        req.setDirection("PH_TO_INVESTOR");
        req.setStatus("REQUESTED");
        req.setMessage(trimTo(body.get("message"), 2000));
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        req = reqRepo.save(req);
        return toConnectionMap(req);
    }

    public List<Map<String, Object>> listForInvestor(UserAccount investor) {
        Long mainPhId = mainPhService.getMainProductionHouseIdOrNull();
        if (mainPhId == null) return List.of();
        return reqRepo.findByInvestorUserIdOrderByUpdatedAtDescIdDesc(investor.getId()).stream()
                .filter(r -> mainPhId.equals(r.getProductionHouseId()))
                .map(this::toConnectionMap)
                .toList();
    }

    public List<Map<String, Object>> listForProductionHouse(ProductionHouse ph) {
        mainPhService.assertMainProductionHouse(ph);
        return reqRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(ph.getId()).stream()
                .map(this::toConnectionMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> respondAsInvestor(UserAccount investor, Long id, String action, String note) {
        InvestorConnectionRequest req = reqRepo.findByIdAndInvestorUserId(id, investor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        return applyResponse(req, "PH_TO_INVESTOR", action, note);
    }

    @Transactional
    public Map<String, Object> respondAsProductionHouse(ProductionHouse ph, Long id, String action, String note) {
        InvestorConnectionRequest req = reqRepo.findByIdAndProductionHouseId(id, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        return applyResponse(req, "INVESTOR_TO_PH", action, note);
    }

    private Map<String, Object> applyResponse(InvestorConnectionRequest req, String expectedIncomingDirection, String action, String note) {
        if (!"REQUESTED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Request has already been responded to");
        }
        if (!expectedIncomingDirection.equalsIgnoreCase(req.getDirection())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the recipient can accept or decline this request");
        }
        String act = action == null ? "" : action.trim().toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(act) || "ACCEPTED".equals(act)) {
            req.setStatus("ACCEPTED");
            req.setAcceptedAt(LocalDateTime.now());
        } else if ("DECLINE".equals(act) || "DECLINED".equals(act)) {
            req.setStatus("DECLINED");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE");
        }
        req.setResponseNote(trimTo(note, 1000));
        req.setUpdatedAt(LocalDateTime.now());
        return toConnectionMap(reqRepo.save(req));
    }

    @Transactional
    public Map<String, Object> markCompleteAsInvestor(UserAccount investor, Long id) {
        InvestorConnectionRequest req = reqRepo.findByIdAndInvestorUserId(id, investor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        if (!"ACCEPTED".equalsIgnoreCase(req.getStatus()) && !"COMPLETED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only accepted discussions can be marked complete");
        }
        req.setInvestorMarkedComplete(true);
        req.setStatus("COMPLETED");
        if (req.getCompletedAt() == null) req.setCompletedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return toConnectionMap(reqRepo.save(req));
    }

    @Transactional
    public Map<String, Object> markCompleteAsProductionHouse(ProductionHouse ph, Long id) {
        InvestorConnectionRequest req = reqRepo.findByIdAndProductionHouseId(id, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        if (!"ACCEPTED".equalsIgnoreCase(req.getStatus()) && !"COMPLETED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only accepted discussions can be marked complete");
        }
        req.setPhMarkedComplete(true);
        req.setStatus("COMPLETED");
        if (req.getCompletedAt() == null) req.setCompletedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());
        return toConnectionMap(reqRepo.save(req));
    }

    // ==================== MESSAGES ====================

    public List<Map<String, Object>> listMessagesForInvestor(UserAccount investor, Long requestId) {
        InvestorConnectionRequest req = reqRepo.findByIdAndInvestorUserId(requestId, investor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        requireChatUnlocked(req);
        return msgRepo.findByConnectionRequestIdOrderByCreatedAtAscIdAsc(req.getId()).stream()
                .map(this::toMsgMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> postMessageAsInvestor(UserAccount investor, Long requestId, String text) {
        InvestorConnectionRequest req = reqRepo.findByIdAndInvestorUserId(requestId, investor.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        requireChatActive(req);
        return saveMessage(req.getId(), investor.getId(), "INVESTOR", investor.getFullName(), text);
    }

    public List<Map<String, Object>> listMessagesForPh(ProductionHouse ph, Long requestId) {
        InvestorConnectionRequest req = reqRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        requireChatUnlocked(req);
        return msgRepo.findByConnectionRequestIdOrderByCreatedAtAscIdAsc(req.getId()).stream()
                .map(this::toMsgMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> postMessageAsPh(ProductionHouse ph, UserAccount phUser, Long requestId, String text) {
        InvestorConnectionRequest req = reqRepo.findByIdAndProductionHouseId(requestId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection request not found"));
        requireChatActive(req);
        return saveMessage(req.getId(), phUser.getId(), "PRODUCTION_HOUSE", ph.getCompanyName(), text);
    }

    private void requireChatUnlocked(InvestorConnectionRequest req) {
        if (!"ACCEPTED".equalsIgnoreCase(req.getStatus()) && !"COMPLETED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Chat unlocks once the connection request is accepted");
        }
    }

    private void requireChatActive(InvestorConnectionRequest req) {
        if (!"ACCEPTED".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Chat is only writable while in discussion (ACCEPTED)");
        }
    }

    private Map<String, Object> saveMessage(Long reqId, Long senderId, String senderRole, String senderName, String text) {
        String clean = trimTo(text, 3000);
        if (clean == null || clean.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required");
        }
        InvestorMessage m = new InvestorMessage();
        m.setConnectionRequestId(reqId);
        m.setSenderUserId(senderId);
        m.setSenderRole(senderRole);
        m.setSenderName(senderName);
        m.setMessageText(clean);
        m.setCreatedAt(LocalDateTime.now());
        return toMsgMap(msgRepo.save(m));
    }

    private Map<String, Object> toConnectionMap(InvestorConnectionRequest r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("investorUserId", r.getInvestorUserId());
        m.put("productionHouseId", r.getProductionHouseId());
        m.put("productionProjectId", r.getProductionProjectId());
        m.put("direction", r.getDirection());
        m.put("status", r.getStatus());
        m.put("message", r.getMessage());
        m.put("responseNote", r.getResponseNote());
        m.put("investorMarkedComplete", r.isInvestorMarkedComplete());
        m.put("phMarkedComplete", r.isPhMarkedComplete());
        m.put("acceptedAt", r.getAcceptedAt());
        m.put("completedAt", r.getCompletedAt());
        m.put("createdAt", r.getCreatedAt());
        m.put("updatedAt", r.getUpdatedAt());

        phRepo.findById(r.getProductionHouseId()).ifPresent(ph -> {
            m.put("productionHouseName", ph.getCompanyName());
            m.put("productionHouseCity", ph.getCity());
        });
        investorProfileRepo.findByUserAccountId(r.getInvestorUserId()).ifPresentOrElse(ip -> {
            m.put("investorName", ip.getInvestorName());
            m.put("investorFirmName", ip.getFirmName());
            m.put("investorCity", ip.getCity());
        }, () -> userRepo.findById(r.getInvestorUserId()).ifPresent(u -> {
            m.put("investorName", u.getFullName());
            m.put("investorCity", u.getCity());
        }));
        if (r.getProductionProjectId() != null) {
            projectRepo.findById(r.getProductionProjectId()).ifPresent(p -> {
                m.put("projectTitle", p.getProjectTitle());
                m.put("projectGenre", p.getGenre());
                m.put("projectStage", p.getProductionStage());
                m.put("estimatedBudget", p.getTotalEstimatedBudget());
            });
        }
        return m;
    }

    private Map<String, Object> toMsgMap(InvestorMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("connectionRequestId", msg.getConnectionRequestId());
        m.put("senderUserId", msg.getSenderUserId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderName", msg.getSenderName());
        m.put("messageText", msg.getMessageText());
        m.put("createdAt", msg.getCreatedAt());
        return m;
    }

    private static String safe(String s) { return s == null ? "" : s; }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (v != null && !v.isBlank()) return v;
        }
        return "";
    }
    private static String trimTo(Object v, int max) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        return s.length() > max ? s.substring(0, max) : s;
    }
    private static Long parseLong(Object v) {
        if (v == null) return null;
        String s = String.valueOf(v).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try { return Long.parseLong(s); } catch (NumberFormatException e) { return null; }
    }
}
