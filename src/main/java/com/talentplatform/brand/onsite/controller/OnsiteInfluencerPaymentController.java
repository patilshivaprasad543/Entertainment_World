package com.talentplatform.brand.onsite.controller;

import com.talentplatform.brand.onsite.model.OnsitePayment;
import com.talentplatform.brand.onsite.repository.OnsiteInvitationRepository;
import com.talentplatform.brand.onsite.repository.OnsitePaymentRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@RestController
@CrossOrigin(origins = "*")
@RequestMapping("/api/v1/influencer-projects")
public class OnsiteInfluencerPaymentController {

    private final OnsitePaymentRepository paymentRepo;
    private final OnsiteInvitationRepository invitationRepo;
    private final com.talentplatform.brand.bph.service.BrandBillingSyncService billingSyncService;

    public OnsiteInfluencerPaymentController(
            OnsitePaymentRepository paymentRepo,
            OnsiteInvitationRepository invitationRepo,
            com.talentplatform.brand.bph.service.BrandBillingSyncService billingSyncService
    ) {
        this.paymentRepo = paymentRepo;
        this.invitationRepo = invitationRepo;
        this.billingSyncService = billingSyncService;
    }

    @GetMapping("/brand/{brandId}/confirmed-transactions")
    public List<Map<String, Object>> confirmedForBrand(@PathVariable("brandId") Long brandId) {
        return billingSyncService.listConfirmedOnsiteTransactions(brandId);
    }

    @PostMapping("/{projectId}/influencers/{influencerId}/payments/online")
    @Transactional
    public ResponseEntity<Map<String, Object>> payOnline(
            @PathVariable("projectId") Long projectId,
            @PathVariable("influencerId") Long influencerId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        OnsitePayment p = findOrInit(projectId, influencerId, body);
        p.setPaymentMode("ONLINE");
        p.setPaymentRef(str(body, "paymentRef", "INF-RZP-" + projectId + "-" + influencerId + "-" + System.currentTimeMillis()));
        p.setBrandPaymentConfirmed(true);
        p.setInfluencerPaymentConfirmed(true);
        p.setStatus("PAID");
        p.setPaidAt(LocalDateTime.now());
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(paymentRepo.save(p)));
    }

    @PostMapping("/{projectId}/influencers/{influencerId}/payments/offline")
    @Transactional
    public ResponseEntity<Map<String, Object>> payOffline(
            @PathVariable("projectId") Long projectId,
            @PathVariable("influencerId") Long influencerId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        OnsitePayment p = findOrInit(projectId, influencerId, body);
        String method = str(body, "offlineMethod", "CASH").toUpperCase();
        String ref = str(body, "referenceNumber", str(body, "paymentRef", ""));
        if (ref.isBlank()) ref = "INF-OFF-" + projectId + "-" + influencerId + "-" + System.currentTimeMillis();
        p.setPaymentMode("OFFLINE");
        p.setOfflineMethod(method);
        p.setPaymentRef(ref);
        p.setReceiptUrl(str(body, "receiptUrl", ""));
        p.setBrandPaymentConfirmed(true);
        p.setInfluencerPaymentConfirmed(false);
        p.setStatus("OFFLINE_CONFIRMATION_PENDING");
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(paymentRepo.save(p)));
    }

    @PatchMapping("/{projectId}/influencers/{influencerId}/payments/confirm")
    @Transactional
    public Map<String, Object> confirmPayment(
            @PathVariable("projectId") Long projectId,
            @PathVariable("influencerId") Long influencerId
    ) {
        OnsitePayment p = paymentRepo.findAll().stream()
                .filter(x -> Objects.equals(x.getProjectId(), projectId) && Objects.equals(x.getTalentId(), influencerId))
                .max(Comparator.comparing(OnsitePayment::getId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pending payment not found."));
        p.setInfluencerPaymentConfirmed(true);
        if (p.isBrandPaymentConfirmed() && p.isInfluencerPaymentConfirmed()) {
            p.setStatus("PAID");
            p.setPaidAt(LocalDateTime.now());
        }
        return toDto(paymentRepo.save(p));
    }

    @PostMapping("/invitations/{invitationId}/payments/offline")
    @Transactional
    public ResponseEntity<Map<String, Object>> payOfflineByInvitation(
            @PathVariable("invitationId") Long invitationId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        var inv = invitationRepo.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        OnsitePayment p = paymentRepo.findAll().stream()
                .filter(x -> Objects.equals(x.getInvitationId(), invitationId) && !"PAID".equalsIgnoreCase(x.getStatus()))
                .max(Comparator.comparing(OnsitePayment::getId))
                .orElseGet(() -> {
                    OnsitePayment np = new OnsitePayment();
                    np.setProjectId(inv.getProjectId());
                    np.setInvitationId(inv.getId());
                    np.setBrandId(inv.getBrandId());
                    np.setTalentId(inv.getTalentId());
                    np.setTalentName(inv.getTalentName());
                    np.setTalentEmail(inv.getTalentEmail());
                    np.setMilestoneType("ON_APPROVAL");
                    np.setAmount(inv.getOfferedBudget() != null ? inv.getOfferedBudget() : BigDecimal.ZERO);
                    return np;
                });
        if (body != null && body.get("amount") != null) {
            try { p.setAmount(new BigDecimal(String.valueOf(body.get("amount")))); } catch (Exception ignored) {}
        }
        String method = str(body, "offlineMethod", "CASH").toUpperCase();
        String ref = str(body, "referenceNumber", str(body, "paymentRef", ""));
        if (ref.isBlank()) ref = "INF-OFF-" + inv.getProjectId() + "-" + inv.getTalentId() + "-" + System.currentTimeMillis();
        p.setPaymentMode("OFFLINE");
        p.setOfflineMethod(method);
        p.setPaymentRef(ref);
        p.setReceiptUrl(str(body, "receiptUrl", ""));
        p.setBrandPaymentConfirmed(true);
        p.setInfluencerPaymentConfirmed(false);
        p.setStatus("OFFLINE_CONFIRMATION_PENDING");
        paymentRepo.save(p);
        inv.setWorkflowStatus("OFFLINE_CONFIRMATION_PENDING");
        invitationRepo.save(inv);
        return ResponseEntity.status(HttpStatus.CREATED).body(toDto(p));
    }

    @PatchMapping("/invitations/{invitationId}/payments/confirm")
    @Transactional
    public Map<String, Object> confirmPaymentByInvitation(@PathVariable("invitationId") Long invitationId) {
        var inv = invitationRepo.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        OnsitePayment p = paymentRepo.findAll().stream()
                .filter(x -> Objects.equals(x.getInvitationId(), invitationId))
                .max(Comparator.comparing(OnsitePayment::getId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        p.setInfluencerPaymentConfirmed(true);
        if (p.isBrandPaymentConfirmed() && p.isInfluencerPaymentConfirmed()) {
            p.setStatus("PAID");
            p.setPaidAt(LocalDateTime.now());
            inv.setWorkflowStatus("PAID");
            invitationRepo.save(inv);
        }
        return toDto(paymentRepo.save(p));
    }

    private OnsitePayment findOrInit(Long projectId, Long influencerId, Map<String, Object> body) {
        OnsitePayment existing = paymentRepo.findAll().stream()
                .filter(x -> Objects.equals(x.getProjectId(), projectId) && Objects.equals(x.getTalentId(), influencerId)
                        && !"PAID".equalsIgnoreCase(x.getStatus()))
                .max(Comparator.comparing(OnsitePayment::getId))
                .orElse(null);
        if (existing != null) {
            if (body != null && body.get("amount") != null) {
                try { existing.setAmount(new BigDecimal(String.valueOf(body.get("amount")))); } catch (Exception ignored) {}
            }
            return existing;
        }
        var inv = invitationRepo.findAll().stream()
                .filter(i -> Objects.equals(i.getProjectId(), projectId) && Objects.equals(i.getTalentId(), influencerId))
                .findFirst().orElse(null);
        OnsitePayment p = new OnsitePayment();
        p.setProjectId(projectId);
        p.setTalentId(influencerId);
        p.setInvitationId(inv != null ? inv.getId() : 0L);
        p.setBrandId(inv != null ? inv.getBrandId() : (body != null && body.get("brandId") != null ? Long.parseLong(String.valueOf(body.get("brandId"))) : 0L));
        p.setTalentName(inv != null ? inv.getTalentName() : str(body, "talentName", "Influencer"));
        p.setTalentEmail(inv != null ? inv.getTalentEmail() : "");
        p.setMilestoneType("ON_APPROVAL");
        BigDecimal amt = BigDecimal.ZERO;
        if (body != null && body.get("amount") != null) {
            try { amt = new BigDecimal(String.valueOf(body.get("amount"))); } catch (Exception ignored) {}
        } else if (inv != null && inv.getOfferedBudget() != null) {
            amt = inv.getOfferedBudget().add(inv.getTravelAllowance() != null ? inv.getTravelAllowance() : BigDecimal.ZERO);
        }
        p.setAmount(amt);
        return p;
    }

    private Map<String, Object> toDto(OnsitePayment p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectId", p.getProjectId());
        m.put("invitationId", p.getInvitationId());
        m.put("brandId", p.getBrandId());
        m.put("talentId", p.getTalentId());
        m.put("talentName", p.getTalentName());
        m.put("amount", p.getAmount());
        m.put("paymentMode", p.getPaymentMode());
        m.put("offlineMethod", p.getOfflineMethod());
        m.put("paymentRef", p.getPaymentRef());
        m.put("receiptUrl", p.getReceiptUrl());
        m.put("brandPaymentConfirmed", p.isBrandPaymentConfirmed());
        m.put("influencerPaymentConfirmed", p.isInfluencerPaymentConfirmed());
        m.put("status", p.getStatus());
        m.put("paidAt", p.getPaidAt());
        return m;
    }

    private String str(Map<String, Object> body, String key, String fallback) {
        if (body == null || body.get(key) == null) return fallback;
        String v = String.valueOf(body.get(key)).trim();
        return v.isBlank() ? fallback : v;
    }
}
