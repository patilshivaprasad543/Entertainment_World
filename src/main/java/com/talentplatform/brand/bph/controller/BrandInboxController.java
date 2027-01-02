package com.talentplatform.brand.bph.controller;

import com.talentplatform.brand.bph.model.*;
import com.talentplatform.brand.bph.repository.*;
import com.talentplatform.brand.model.EventSponsorshipApplication;
import com.talentplatform.brand.onsite.model.OnsiteInvitation;
import com.talentplatform.brand.onsite.repository.OnsiteInvitationRepository;
import com.talentplatform.brand.repository.EventSponsorshipApplicationRepository;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@CrossOrigin(origins = "*")
public class BrandInboxController {

    private final WorkspaceAccessService accessService;
    private final SponsorshipDealRepository dealRepo;
    private final SponsorshipPitchRepository pitchRepo;
    private final SponsorshipPaymentRepository paymentRepo;
    private final ProjectSponsorshipOfferRepository offerRepo;
    private final OnsiteInvitationRepository onsiteInvRepo;
    private final EventSponsorshipApplicationRepository eventAppRepo;

    // Lightweight per-brand read-state tracker for aggregated alerts
    private final Map<Long, Set<String>> readAlertIds = new ConcurrentHashMap<>();

    public BrandInboxController(
            WorkspaceAccessService accessService,
            SponsorshipDealRepository dealRepo,
            SponsorshipPitchRepository pitchRepo,
            SponsorshipPaymentRepository paymentRepo,
            ProjectSponsorshipOfferRepository offerRepo,
            OnsiteInvitationRepository onsiteInvRepo,
            EventSponsorshipApplicationRepository eventAppRepo
    ) {
        this.accessService = accessService;
        this.dealRepo = dealRepo;
        this.pitchRepo = pitchRepo;
        this.paymentRepo = paymentRepo;
        this.offerRepo = offerRepo;
        this.onsiteInvRepo = onsiteInvRepo;
        this.eventAppRepo = eventAppRepo;
    }

    // ==================== 1. OUTBOUND: MY INVITATIONS (SENT HISTORY) ====================

    @GetMapping("/api/v1/brand/{brandId}/my-invitations")
    public List<Map<String, Object>> myInvitations(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        Long bid = m.brand().getId();
        List<Map<String, Object>> out = new ArrayList<>();

        // Studio Sponsorship Requests (SponsorshipDeal)
        try {
            Set<Long> seenDeals = new HashSet<>();
            for (SponsorshipDeal d : dealRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(bid)) {
                if ("BRAND_REQUEST".equalsIgnoreCase(d.getSourceType())) {
                    seenDeals.add(d.getSourceOfferId() != null ? d.getSourceOfferId() : -1L);
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", "SPN-" + d.getId());
                    row.put("module", "SPONSORSHIPS");
                    row.put("moduleLabel", "Studio Sponsorship");
                    row.put("recipient", d.getProductionHouseName() != null ? d.getProductionHouseName() : "Production House");
                    row.put("title", d.getProjectTitle() != null ? d.getProjectTitle() : "Studio Project");
                    row.put("budget", d.getBaseAmount());
                    row.put("status", normalizeInvStatus(d.getStatus()));
                    row.put("rawStatus", d.getStatus());
                    row.put("dateSent", d.getCreatedAt());
                    row.put("targetPage", "ph-promotion");
                    row.put("targetTab", "deals");
                    out.add(row);
                }
            }
            for (ProjectSponsorshipOffer o : offerRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(bid)) {
                if ("BRAND".equalsIgnoreCase(o.getInitiatedBy()) && !seenDeals.contains(o.getId())) {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", "OFF-" + o.getId());
                    row.put("module", "SPONSORSHIPS");
                    row.put("moduleLabel", "Studio Sponsorship");
                    row.put("recipient", o.getProductionHouseName() != null ? o.getProductionHouseName() : "Production House");
                    row.put("title", o.getProjectTitle() != null ? o.getProjectTitle() : "Studio Project");
                    row.put("budget", o.getOfferedAmount());
                    row.put("status", normalizeInvStatus(o.getStatus()));
                    row.put("rawStatus", o.getStatus());
                    row.put("dateSent", o.getCreatedAt());
                    row.put("targetPage", "ph-promotion");
                    row.put("targetTab", "deals");
                    out.add(row);
                }
            }
        } catch (Exception ignored) {}

        // Influencer Project Invitations
        try {
            for (OnsiteInvitation inv : onsiteInvRepo.findAll()) {
                if (!Objects.equals(inv.getBrandId(), bid)) continue;
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", "INF-" + inv.getId());
                row.put("module", "INFLUENCERS");
                row.put("moduleLabel", "Influencer Invite");
                row.put("recipient", inv.getTalentName() != null ? inv.getTalentName() : "Influencer");
                row.put("title", "Influencer Project #" + inv.getProjectId());
                row.put("budget", inv.getOfferedBudget());
                row.put("status", normalizeInvStatus(inv.getStatus()));
                row.put("rawStatus", inv.getStatus());
                row.put("dateSent", inv.getCreatedAt());
                row.put("targetPage", "onsite-projects");
                row.put("targetTab", "");
                out.add(row);
            }
        } catch (Exception ignored) {}

        // Event Sponsorship Enquiries / Invites
        try {
            String brandEmail = m.brand().getAccountEmail();
            for (EventSponsorshipApplication app : eventAppRepo.findAll()) {
                if (brandEmail == null || !brandEmail.equalsIgnoreCase(app.getBrandEmail())) continue;
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("id", "EVT-" + app.getId());
                row.put("module", "EVENTS");
                row.put("moduleLabel", "Event Invite");
                row.put("recipient", app.getEventCompanyName() != null ? app.getEventCompanyName() : "Event Organizer");
                row.put("title", app.getEventTitle() != null ? app.getEventTitle() : "Event Sponsorship");
                row.put("budget", app.getTotalAmountInr() != null ? app.getTotalAmountInr() : app.getTierRateInr());
                row.put("status", normalizeInvStatus(app.getStatus()));
                row.put("rawStatus", app.getStatus());
                row.put("dateSent", app.getCreatedAt());
                row.put("targetPage", "events-venues");
                row.put("targetTab", "");
                out.add(row);
            }
        } catch (Exception ignored) {}

        out.sort((a, b) -> {
            LocalDateTime da = a.get("dateSent") instanceof LocalDateTime t ? t : LocalDateTime.MIN;
            LocalDateTime db = b.get("dateSent") instanceof LocalDateTime t ? t : LocalDateTime.MIN;
            return db.compareTo(da);
        });
        return out;
    }

    // ==================== 2. INCOMING: NOTIFICATION BELL ALERTS & REQUESTS ====================

    @GetMapping("/api/v1/brand/{brandId}/alerts")
    public Map<String, Object> brandNotifications(@PathVariable("brandId") Long brandId, HttpServletRequest req) {
        var m = accessService.requireAccess(req, brandId);
        Long bid = m.brand().getId();
        Set<String> readSet = readAlertIds.getOrDefault(bid, Set.of());
        List<Map<String, Object>> items = new ArrayList<>();

        // Incoming pitches on brand sponsorship briefs
        try {
            for (SponsorshipPitch p : pitchRepo.findByBrandIdOrderByCreatedAtDescIdDesc(bid)) {
                String aid = "PITCH-" + p.getId();
                items.add(alert(aid, "SPONSORSHIPS", "Sponsorships",
                        (p.getProductionHouseName() != null ? p.getProductionHouseName() : "Studio")
                                + " pitched \"" + (p.getProjectTitle() != null ? p.getProjectTitle() : "Project") + "\"",
                        p.getCreatedAt(), readSet.contains(aid), "ph-promotion", "briefs"));
            }
        } catch (Exception ignored) {}

        // Sponsorship deal updates (signed agreements, submitted deliverables, pending payments)
        try {
            for (SponsorshipDeal d : dealRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(bid)) {
                String st = String.valueOf(d.getStatus()).toUpperCase();
                if ("DRAFT_SUBMITTED".equals(st)) {
                    String aid = "DEAL-DRAFT-" + d.getId();
                    items.add(alert(aid, "SPONSORSHIPS", "Sponsorships",
                            d.getProductionHouseName() + " submitted rough cut / proof for \"" + d.getProjectTitle() + "\".",
                            d.getDraftSubmittedAt() != null ? d.getDraftSubmittedAt() : d.getUpdatedAt(),
                            readSet.contains(aid), "ph-promotion", "deals"));
                } else if ("PENDING_AGREEMENT".equals(st) || "PENDING_PAYMENT".equals(st)) {
                    String aid = "DEAL-ACT-" + d.getId() + "-" + st;
                    items.add(alert(aid, "SPONSORSHIPS", "Sponsorships",
                            "Action required on \"" + d.getProjectTitle() + "\" (" + st.replace("_", " ") + ").",
                            d.getUpdatedAt(), readSet.contains(aid), "ph-promotion", "deals"));
                }
            }
        } catch (Exception ignored) {}

        // Payments (confirmed / offline / cash)
        try {
            for (SponsorshipPayment pay : paymentRepo.findByBrandIdOrderByCreatedAtDescIdDesc(bid)) {
                String aid = "PAY-" + pay.getId() + "-" + pay.getStatus();
                String msg = "PAID".equalsIgnoreCase(pay.getStatus()) || "CONFIRMED".equalsIgnoreCase(pay.getStatus())
                        ? "Payment confirmed: ₹" + pay.getTotalAmount() + " for \"" + pay.getProjectTitle() + "\"."
                        : "Payment update (" + pay.getStatus().replace("_", " ") + "): ₹" + pay.getTotalAmount() + " for \"" + pay.getProjectTitle() + "\".";
                items.add(alert(aid, "PAYMENTS", "Payments", msg,
                        pay.getConfirmedAt() != null ? pay.getConfirmedAt() : pay.getCreatedAt(),
                        readSet.contains(aid), "billing", ""));
            }
        } catch (Exception ignored) {}

        // Event Sponsorship responses
        try {
            String brandEmail = m.brand().getAccountEmail();
            for (EventSponsorshipApplication app : eventAppRepo.findAll()) {
                if (brandEmail == null || !brandEmail.equalsIgnoreCase(app.getBrandEmail())) continue;
                String aid = "EVT-AL-" + app.getId() + "-" + app.getStatus();
                items.add(alert(aid, "EVENTS", "Events",
                        "Event \"" + (app.getEventTitle() != null ? app.getEventTitle() : "Event") + "\" status: " + app.getStatus(),
                        app.getUpdatedAt() != null ? app.getUpdatedAt() : app.getCreatedAt(),
                        readSet.contains(aid), "events-venues", ""));
            }
        } catch (Exception ignored) {}

        items.sort((a, b) -> {
            LocalDateTime da = a.get("createdAt") instanceof LocalDateTime t ? t : LocalDateTime.MIN;
            LocalDateTime db = b.get("createdAt") instanceof LocalDateTime t ? t : LocalDateTime.MIN;
            return db.compareTo(da);
        });

        long unreadCount = items.stream().filter(i -> !Boolean.TRUE.equals(i.get("read"))).count();
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("items", items);
        res.put("unreadCount", unreadCount);
        return res;
    }

    @RequestMapping(value = "/api/v1/brand/{brandId}/alerts/{alertId}/read", method = {RequestMethod.PATCH, RequestMethod.POST})
    public Map<String, Object> markRead(
            @PathVariable("brandId") Long brandId,
            @PathVariable("alertId") String alertId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        readAlertIds.computeIfAbsent(m.brand().getId(), k -> ConcurrentHashMap.newKeySet()).add(alertId);
        return Map.of("ok", true, "id", alertId);
    }

    @RequestMapping(value = "/api/v1/brand/{brandId}/alerts/read-all", method = {RequestMethod.PATCH, RequestMethod.POST})
    public Map<String, Object> markAllRead(
            @PathVariable("brandId") Long brandId,
            @RequestBody(required = false) Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        Set<String> set = readAlertIds.computeIfAbsent(m.brand().getId(), k -> ConcurrentHashMap.newKeySet());
        if (body != null && body.get("ids") instanceof Collection<?> ids) {
            for (Object id : ids) set.add(String.valueOf(id));
        }
        return Map.of("ok", true);
    }

    private Map<String, Object> alert(String id, String module, String moduleLabel, String message,
                                      LocalDateTime createdAt, boolean read, String targetPage, String targetTab) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", id);
        m.put("module", module);
        m.put("moduleLabel", moduleLabel);
        m.put("message", message);
        m.put("createdAt", createdAt != null ? createdAt : LocalDateTime.now());
        m.put("read", read);
        m.put("targetPage", targetPage);
        m.put("targetTab", targetTab);
        return m;
    }

    private String normalizeInvStatus(String s) {
        String u = String.valueOf(s == null ? "PENDING" : s).toUpperCase();
        if (List.of("ACCEPTED", "APPROVED", "ACTIVE_WORK", "COMPLETED", "BARTER_ACTIVE", "PAID", "CONFIRMED").contains(u)) return "ACCEPTED";
        if (List.of("DECLINED", "REJECTED", "CANCELLED", "DISPUTED").contains(u)) return "DECLINED";
        if (List.of("NEGOTIATING", "COUNTER_OFFERED", "PENDING_AGREEMENT", "PENDING_PAYMENT", "CASH_CONFIRMATION_PENDING", "OFFLINE_PROOF_SUBMITTED").contains(u)) return "NEGOTIATING";
        return "PENDING";
    }
}
