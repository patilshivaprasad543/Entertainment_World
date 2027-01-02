package com.talentplatform.brand.bph.service;

import com.talentplatform.brand.onsite.model.OnsitePayment;
import com.talentplatform.brand.onsite.repository.OnsitePaymentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class BrandBillingSyncService {

    private final OnsitePaymentRepository onsitePaymentRepo;

    public BrandBillingSyncService(OnsitePaymentRepository onsitePaymentRepo) {
        this.onsitePaymentRepo = onsitePaymentRepo;
    }

    /**
     * Returns all confirmed Influencer Project payouts (Online & Mutual-Confirmed Offline)
     * for the given brand, with defensive null-safe defaults.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listConfirmedOnsiteTransactions(Long brandId) {
        List<Map<String, Object>> out = new ArrayList<>();
        try {
            for (OnsitePayment p : onsitePaymentRepo.findAll()) {
                try {
                    if (!Objects.equals(p.getBrandId(), brandId)) continue;
                    String st = String.valueOf(p.getStatus()).toUpperCase();
                    boolean confirmed = "PAID".equals(st) || "CONFIRMED".equals(st)
                            || (p.isBrandPaymentConfirmed() && p.isInfluencerPaymentConfirmed());
                    if (!confirmed) continue;

                    BigDecimal amt = p.getAmount() != null ? p.getAmount() : BigDecimal.ZERO;
                    if (amt.compareTo(BigDecimal.ZERO) <= 0) continue;

                    String mode = "OFFLINE".equalsIgnoreCase(p.getPaymentMode())
                            ? "OFFLINE - " + (p.getOfflineMethod() != null && !p.getOfflineMethod().isBlank() ? p.getOfflineMethod() : "CASH")
                            : "RAZORPAY";
                    String ref = (p.getPaymentRef() != null && !p.getPaymentRef().isBlank())
                            ? p.getPaymentRef() : "INF-" + p.getId();

                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", p.getId());
                    m.put("invoiceNumber", "INV-INF-" + p.getId());
                    m.put("receiptNumber", "RCPT-INF-" + p.getId());
                    m.put("transactionId", ref);
                    m.put("projectId", p.getProjectId());
                    m.put("counterpartyName", p.getTalentName() != null && !p.getTalentName().isBlank() ? p.getTalentName() : "Influencer");
                    m.put("purpose", "Influencer Project #" + p.getProjectId() + " — " + (p.getMilestoneType() != null ? p.getMilestoneType().replace("_", " ") : "Payout"));
                    m.put("paymentMode", mode);
                    m.put("amount", amt);
                    m.put("baseAmount", amt);
                    m.put("gstAmount", BigDecimal.ZERO);
                    m.put("date", p.getPaidAt() != null ? p.getPaidAt() : (p.getCreatedAt() != null ? p.getCreatedAt() : LocalDateTime.now()));
                    m.put("status", "PAID");
                    out.add(m);
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {}
        out.sort((a, b) -> {
            LocalDateTime da = a.get("date") instanceof LocalDateTime t ? t : LocalDateTime.MIN;
            LocalDateTime db = b.get("date") instanceof LocalDateTime t ? t : LocalDateTime.MIN;
            return db.compareTo(da);
        });
        return out;
    }
}
