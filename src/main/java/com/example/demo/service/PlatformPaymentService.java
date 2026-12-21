package com.example.demo.service;

import com.example.demo.model.PlatformPaymentRecord;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.PlatformPaymentRecordRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class PlatformPaymentService {

    private final PlatformPaymentRecordRepository paymentRepository;
    private final UserAccountRepository userAccountRepository;
    private final PlatformValidationService validationService;
    private final AuditLogService auditLogService;
    private final VendorNotificationRepository notificationRepository;

    public PlatformPaymentService(
            PlatformPaymentRecordRepository paymentRepository,
            UserAccountRepository userAccountRepository,
            PlatformValidationService validationService,
            AuditLogService auditLogService,
            VendorNotificationRepository notificationRepository
    ) {
        this.paymentRepository = paymentRepository;
        this.userAccountRepository = userAccountRepository;
        this.validationService = validationService;
        this.auditLogService = auditLogService;
        this.notificationRepository = notificationRepository;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listForUser(UserAccount actor, String relatedModule, Long relatedRecordId) {
        List<PlatformPaymentRecord> list;
        if (relatedModule != null && !relatedModule.isBlank() && relatedRecordId != null) {
            list = paymentRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc(relatedModule.trim().toUpperCase(), relatedRecordId);
            if (actor.getRole() != UserRole.ADMIN) {
                list = list.stream()
                        .filter(p -> p.getPayer().getId().equals(actor.getId()) || p.getReceiver().getId().equals(actor.getId()))
                        .toList();
            }
        } else if (actor.getRole() == UserRole.ADMIN) {
            list = paymentRepository.findAll();
        } else {
            list = paymentRepository.findByParticipantId(actor.getId());
        }
        return list.stream().map(this::toMap).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getOne(UserAccount actor, Long id) {
        PlatformPaymentRecord p = paymentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        validationService.requireParticipantOrAdmin(actor, p.getPayer().getId(), p.getReceiver().getId(), "payment record");
        return toMap(p);
    }

    @Transactional
    public Map<String, Object> createRecord(UserAccount actor, Map<String, Object> body) {
        Long receiverId = toLong(body.get("receiverId"));
        if (receiverId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "receiverId is required.");
        UserAccount receiver = userAccountRepository.findById(receiverId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receiver user not found."));
        Long payerId = toLong(body.get("payerId"));
        UserAccount payer = (actor.getRole() == UserRole.ADMIN && payerId != null)
                ? userAccountRepository.findById(payerId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payer user not found."))
                : actor;

        String module = reqStr(body.get("relatedModule"), "relatedModule").trim().toUpperCase();
        Long recordId = toLong(body.get("relatedRecordId"));
        if (recordId == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "relatedRecordId is required.");

        BigDecimal total = toDecimal(body.get("totalAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO);
        BigDecimal adv = toDecimal(body.get("advanceAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO);
        BigDecimal paid = toDecimal(body.get("paidAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO);
        BigDecimal maxWithGst = total.multiply(new BigDecimal("1.18")).setScale(2, java.math.RoundingMode.HALF_UP);
        if (paid.compareTo(maxWithGst) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "paidAmount cannot exceed totalAmount with 18% GST.");
        }

        PlatformPaymentRecord p = new PlatformPaymentRecord();
        p.setTransactionReference("TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        p.setRelatedModule(module);
        p.setRelatedRecordId(recordId);
        p.setPayer(payer);
        p.setReceiver(receiver);
        p.setTotalAmount(total);
        p.setAdvanceAmount(adv);
        p.setPaidAmount(paid);
        p.setPendingAmount(total.subtract(paid).max(BigDecimal.ZERO));
        p.setPaymentMethod(body.get("paymentMethod") != null ? String.valueOf(body.get("paymentMethod")).trim().toUpperCase() : "MANUAL_RECORD");
        p.setPaymentDate(body.get("paymentDate") != null && !String.valueOf(body.get("paymentDate")).isBlank()
                ? LocalDate.parse(String.valueOf(body.get("paymentDate")).trim()) : LocalDate.now());
        String status = deriveStatus(total, paid, body.get("paymentStatus") != null ? String.valueOf(body.get("paymentStatus")) : null);
        p.setPaymentStatus(status);
        p.setDescription(body.get("description") == null ? "Manual payment tracking record" : String.valueOf(body.get("description")));
        p.setCreatedAt(LocalDateTime.now());
        p.setUpdatedAt(LocalDateTime.now());
        PlatformPaymentRecord saved = paymentRepository.save(p);

        auditLogService.record(actor, "PAYMENT_RECORD_CREATED", module, saved.getId(), null, saved.getPaymentStatus(),
                "Payment record " + saved.getTransactionReference() + " (₹" + saved.getPaidAmount() + "/₹" + saved.getTotalAmount() + ")");
        notificationRepository.save(new VendorNotification(receiver,
                "Payment Record " + saved.getTransactionReference(),
                "Payment tracking record updated: " + saved.getPaymentStatus() + " (Paid ₹" + saved.getPaidAmount() + ").",
                "PAYMENT_UPDATED", saved.getId()));
        return toMap(saved);
    }

    @Transactional
    public Map<String, Object> updatePaymentStatus(UserAccount actor, Long id, Map<String, Object> body) {
        PlatformPaymentRecord p = paymentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        validationService.requireParticipantOrAdmin(actor, p.getPayer().getId(), p.getReceiver().getId(), "payment record");

        String prev = p.getPaymentStatus();
        if (body.containsKey("paidAmount") && body.get("paidAmount") != null) {
            BigDecimal paid = toDecimal(body.get("paidAmount"), p.getPaidAmount()).max(BigDecimal.ZERO);
            BigDecimal maxWithGst = p.getTotalAmount().multiply(new BigDecimal("1.18")).setScale(2, java.math.RoundingMode.HALF_UP);
            if (paid.compareTo(maxWithGst) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "paidAmount cannot exceed totalAmount with 18% GST.");
            }
            p.setPaidAmount(paid);
            p.setPendingAmount(p.getTotalAmount().subtract(paid).max(BigDecimal.ZERO));
        }
        String requestedStatus = body.get("paymentStatus") != null ? String.valueOf(body.get("paymentStatus")) : null;
        String nextStatus = requestedStatus != null && !requestedStatus.isBlank()
                ? validationService.validateTransition("PAYMENT", prev, requestedStatus)
                : deriveStatus(p.getTotalAmount(), p.getPaidAmount(), prev);

        p.setPaymentStatus(nextStatus);
        if (body.get("paymentMethod") != null && !String.valueOf(body.get("paymentMethod")).isBlank()) {
            p.setPaymentMethod(String.valueOf(body.get("paymentMethod")).trim().toUpperCase());
        }
        if (body.get("paymentDate") != null && !String.valueOf(body.get("paymentDate")).isBlank()) {
            p.setPaymentDate(LocalDate.parse(String.valueOf(body.get("paymentDate")).trim()));
        }
        if (body.get("description") != null && !String.valueOf(body.get("description")).isBlank()) {
            String desc = String.valueOf(body.get("description")).trim();
            p.setDescription(desc.length() > 500 ? desc.substring(0, 500) : desc);
        }
        String rzpPayId = body.get("razorpayPaymentId") != null ? String.valueOf(body.get("razorpayPaymentId")).trim() : "";
        if (!rzpPayId.isBlank()) {
            String baseDesc = p.getDescription() == null ? "Vendor payment" : p.getDescription().trim();
            if (!baseDesc.contains(rzpPayId)) {
                String updatedDesc = baseDesc + " [Razorpay: " + rzpPayId + "]";
                p.setDescription(updatedDesc.length() > 500 ? updatedDesc.substring(0, 500) : updatedDesc);
            }
        }
        p.setUpdatedAt(LocalDateTime.now());
        PlatformPaymentRecord saved = paymentRepository.save(p);

        auditLogService.record(actor, "PAYMENT_STATUS_UPDATED", p.getRelatedModule(), p.getId(), prev, nextStatus,
                "Payment " + p.getTransactionReference() + " moved from " + prev + " to " + nextStatus);
        UserAccount other = actor.getId().equals(p.getPayer().getId()) ? p.getReceiver() : p.getPayer();
        notificationRepository.save(new VendorNotification(other,
                "Payment Status: " + nextStatus,
                "Payment " + p.getTransactionReference() + " is now " + nextStatus + " (Pending ₹" + p.getPendingAmount() + ").",
                "PAYMENT_" + nextStatus, p.getId()));
        return toMap(saved);
    }

    @Transactional
    public void deleteRecord(UserAccount actor, Long id) {
        PlatformPaymentRecord p = paymentRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        if (actor.getRole() != UserRole.ADMIN && !p.getPayer().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the payer or an admin can delete this payment record.");
        }
        paymentRepository.delete(p);
        auditLogService.record(actor, "PAYMENT_RECORD_DELETED", p.getRelatedModule(), id, p.getPaymentStatus(), "DELETED",
                "Deleted payment record " + p.getTransactionReference());
    }

    private String deriveStatus(BigDecimal total, BigDecimal paid, String requested) {
        if (requested != null && !requested.isBlank()) return requested.trim().toUpperCase();
        if (total.compareTo(BigDecimal.ZERO) > 0 && paid.compareTo(total) >= 0) return "PAID";
        if (paid.compareTo(BigDecimal.ZERO) > 0) return "PARTIALLY_PAID";
        return "PENDING";
    }

    private Map<String, Object> toMap(PlatformPaymentRecord p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("transactionReference", p.getTransactionReference());
        m.put("relatedModule", p.getRelatedModule());
        m.put("relatedRecordId", p.getRelatedRecordId());
        m.put("payerId", p.getPayer().getId());
        m.put("payerName", p.getPayer().getFullName());
        m.put("payerRole", p.getPayer().getRole() != null ? p.getPayer().getRole().name() : "");
        m.put("receiverId", p.getReceiver().getId());
        m.put("receiverName", p.getReceiver().getFullName());
        m.put("receiverRole", p.getReceiver().getRole() != null ? p.getReceiver().getRole().name() : "");
        m.put("totalAmount", p.getTotalAmount());
        m.put("advanceAmount", p.getAdvanceAmount());
        m.put("paidAmount", p.getPaidAmount());
        m.put("pendingAmount", p.getPendingAmount());
        m.put("paymentMethod", p.getPaymentMethod());
        m.put("paymentDate", p.getPaymentDate() == null ? null : p.getPaymentDate().toString());
        m.put("paymentStatus", p.getPaymentStatus());
        m.put("description", p.getDescription());
        m.put("createdAt", p.getCreatedAt() == null ? "" : p.getCreatedAt().toString());
        return m;
    }

    private static String reqStr(Object o, String field) {
        if (o == null || String.valueOf(o).isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
        return String.valueOf(o);
    }
    private static Long toLong(Object o) { return (o == null || String.valueOf(o).isBlank()) ? null : Long.parseLong(String.valueOf(o).trim()); }
    private static BigDecimal toDecimal(Object o, BigDecimal def) { return (o == null || String.valueOf(o).isBlank()) ? def : new BigDecimal(String.valueOf(o).trim()); }
}
