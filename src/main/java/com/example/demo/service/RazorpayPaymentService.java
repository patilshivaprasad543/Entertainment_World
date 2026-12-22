package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.enums.PlanType;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.PaymentInvoice;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.PaymentInvoiceRepository;
import in.sp.main.controller.SubscriptionController;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.ProductionExpense;
import in.sp.main.entity.SubscriptionPass;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.ProductionExpenseRepository;
import in.sp.main.repository.SubscriptionPassRepository;
import in.sp.main.service.NotificationService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Handles real Razorpay order creation, HMAC-SHA256 signature verification,
 * webhook signature verification, and transactional downstream fulfillment across all portals.
 */
@Service
public class RazorpayPaymentService {

    private static final TypeReference<Map<String, Object>> MAP_TYPE = new TypeReference<>() {};

    private final Environment environment;
    private final RazorpayGatewayClient gatewayClient;
    private final RazorpayPaymentTransactionRepository transactionRepository;
    private final SessionAuthService sessionAuthService;
    private final ObjectMapper objectMapper;
    private final CastingCompanyRepository castingCompanyRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final SubscriptionService subscriptionService;
    private final SubscriptionPassRepository subscriptionPassRepository;
    private final SubscriptionController castingSubscriptionController;
    private final EventRepository eventRepository;
    private final UserAudienceBookingRepository audienceBookingRepository;
    private final VendorNotificationRepository vendorNotificationRepository;
    private final PlatformPaymentRecordRepository platformPaymentRepository;
    private final InvestorWorkspaceService investorWorkspaceService;
    private final EventManagementService eventManagementService;
    private final VendorPortalService vendorPortalService;
    private final VenueManagementService venueManagementService;
    private final CategoryVendorInvoiceRepository categoryInvoiceRepository;
    private final ProductionExpenseRepository productionExpenseRepository;
    private final ArtistProfileRepository artistProfileRepository;
    private final NotificationService notificationService;
    private final BrandProfileRepository brandProfileRepository;
    private final PaymentInvoiceRepository brandInvoiceRepository;
    private final MoviePromotionService moviePromotionService;
    private final BrandPromotionService brandPromotionService;
    private final UserAccountRepository userAccountRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.EventPaymentRecordRepository eventPaymentRecordRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private RazorpayWebhookLogRepository webhookLogRepository;

    @org.springframework.context.annotation.Lazy
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private FaceRequestPaymentGatewayCallback faceRequestPaymentCallback;

    public RazorpayPaymentService(
            Environment environment,
            RazorpayGatewayClient gatewayClient,
            RazorpayPaymentTransactionRepository transactionRepository,
            SessionAuthService sessionAuthService,
            ObjectMapper objectMapper,
            CastingCompanyRepository castingCompanyRepository,
            SubscriptionPlanRepository subscriptionPlanRepository,
            SubscriptionService subscriptionService,
            SubscriptionPassRepository subscriptionPassRepository,
            SubscriptionController castingSubscriptionController,
            EventRepository eventRepository,
            UserAudienceBookingRepository audienceBookingRepository,
            VendorNotificationRepository vendorNotificationRepository,
            PlatformPaymentRecordRepository platformPaymentRepository,
            InvestorWorkspaceService investorWorkspaceService,
            EventManagementService eventManagementService,
            VendorPortalService vendorPortalService,
            VenueManagementService venueManagementService,
            CategoryVendorInvoiceRepository categoryInvoiceRepository,
            ProductionExpenseRepository productionExpenseRepository,
            ArtistProfileRepository artistProfileRepository,
            NotificationService notificationService,
            BrandProfileRepository brandProfileRepository,
            PaymentInvoiceRepository brandInvoiceRepository,
            MoviePromotionService moviePromotionService,
            BrandPromotionService brandPromotionService,
            UserAccountRepository userAccountRepository
    ) {
        this.environment = environment;
        this.gatewayClient = gatewayClient;
        this.transactionRepository = transactionRepository;
        this.sessionAuthService = sessionAuthService;
        this.objectMapper = objectMapper;
        this.castingCompanyRepository = castingCompanyRepository;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.subscriptionService = subscriptionService;
        this.subscriptionPassRepository = subscriptionPassRepository;
        this.castingSubscriptionController = castingSubscriptionController;
        this.eventRepository = eventRepository;
        this.audienceBookingRepository = audienceBookingRepository;
        this.vendorNotificationRepository = vendorNotificationRepository;
        this.platformPaymentRepository = platformPaymentRepository;
        this.investorWorkspaceService = investorWorkspaceService;
        this.eventManagementService = eventManagementService;
        this.vendorPortalService = vendorPortalService;
        this.venueManagementService = venueManagementService;
        this.categoryInvoiceRepository = categoryInvoiceRepository;
        this.productionExpenseRepository = productionExpenseRepository;
        this.artistProfileRepository = artistProfileRepository;
        this.notificationService = notificationService;
        this.brandProfileRepository = brandProfileRepository;
        this.brandInvoiceRepository = brandInvoiceRepository;
        this.moviePromotionService = moviePromotionService;
        this.brandPromotionService = brandPromotionService;
        this.userAccountRepository = userAccountRepository;
    }

    public Map<String, Object> getPublicConfig() {
        String keyId = resolveKeyIdOptional();
        String keySecret = resolveKeySecretOptional();
        Map<String, Object> cfg = new LinkedHashMap<>();
        cfg.put("configured", !keyId.isBlank() && !keySecret.isBlank());
        cfg.put("keyId", keyId);
        return cfg;
    }

    @Transactional
    public Map<String, Object> createOrder(HttpServletRequest request, Map<String, Object> body) {
        Map<String, Object> metadata = asMap(body.get("metadata"));
        String moduleType = nonBlank(str(metadata.get("moduleType")), str(body.get("moduleType")));
        if (moduleType.isBlank()) moduleType = "GENERAL";
        moduleType = moduleType.trim().toUpperCase(Locale.ROOT);

        PayerIdentity payer = requireAuthenticatedPayer(request, moduleType);
        String keyId = requireKeyId();
        String keySecret = requireKeySecret();

        Long referenceId = parseLong(metadata.get("referenceId"));
        if (referenceId == null) {
            referenceId = parseLong(metadata.get("targetId"));
        }
        if (referenceId == null) {
            referenceId = parseLong(metadata.get("expenseId"));
        }

        String currency = nonBlank(str(body.get("currency")), "INR").trim().toUpperCase(Locale.ROOT);
        BigDecimal requestedAmount = parseDecimal(body.get("amount"));
        BigDecimal authoritativeInr = resolveAuthoritativeAmount(payer, moduleType, metadata, requestedAmount);

        if (authoritativeInr == null || authoritativeInr.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment amount must be greater than zero INR.");
        }

        long amountPaise = Math.round(authoritativeInr.doubleValue() * 100.0);
        if (amountPaise < 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Minimum payable Razorpay amount is ₹1.00 (100 paise).");
        }

        String internalTxnRef = "RZP-" + LocalDate.now().toString().replace("-", "") + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String rawReceipt = nonBlank(str(body.get("receipt")), internalTxnRef);
        String receipt = rawReceipt.length() > 40 ? rawReceipt.substring(0, 40) : rawReceipt;

        Map<String, String> notes = sanitizeNotes(metadata, moduleType, payer, internalTxnRef);
        RazorpayGatewayClient.RazorpayOrderResult order = gatewayClient.createOrder(
                keyId, keySecret, amountPaise, currency, receipt, notes
        );

        RazorpayPaymentTransaction tx = new RazorpayPaymentTransaction();
        tx.setInternalTxnRef(internalTxnRef);
        tx.setRazorpayOrderId(order.orderId());
        tx.setModuleType(moduleType);
        tx.setReferenceId(referenceId);
        if ("FACE_REQUEST_PAYMENT".equalsIgnoreCase(moduleType)) {
            Long prId = parseLong(metadata.get("paymentRequestId"));
            if (prId == null) prId = referenceId;
            Long frId = parseLong(metadata.get("faceRequestId"));
            tx.setPaymentRequestId(prId);
            tx.setFaceRequestId(frId);
            if (referenceId == null && prId != null) tx.setReferenceId(prId);
        }
        String hintMethod = nonBlank(str(metadata.get("paymentMethod")), str(body.get("paymentMethod")));
        if (!hintMethod.isBlank()) {
            tx.setPaymentMethod(truncate(hintMethod.trim().toUpperCase(Locale.ROOT), 40));
        }
        tx.setPayerUserId(payer.user() != null ? payer.user().getId() : null);
        tx.setPayerCompanyId(payer.company() != null ? payer.company().getId() : null);
        tx.setPayerRole(payer.role());
        tx.setPayerName(truncate(payer.name(), 160));
        tx.setPayerEmail(truncate(payer.email(), 160));
        tx.setAmountInr(authoritativeInr.setScale(2, RoundingMode.HALF_UP));
        tx.setAmountPaise(order.amountPaise());
        tx.setCurrency(order.currency());
        tx.setReceipt(receipt);
        tx.setMetadataJson(objectMapper.writeValueAsString(metadata));
        tx.setStatus("CREATED");
        tx.setCreatedAt(LocalDateTime.now());
        tx.setUpdatedAt(LocalDateTime.now());
        transactionRepository.save(tx);

        Map<String, Object> prefill = new LinkedHashMap<>();
        prefill.put("name", payer.name());
        prefill.put("email", payer.email());
        prefill.put("contact", payer.contact());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("orderId", order.orderId());
        out.put("amount", order.amountPaise());
        out.put("amountInr", tx.getAmountInr());
        out.put("currency", order.currency());
        out.put("keyId", keyId);
        out.put("internalTxnRef", internalTxnRef);
        out.put("receipt", receipt);
        out.put("moduleType", moduleType);
        out.put("prefill", prefill);
        return out;
    }

    @Transactional
    public Map<String, Object> verifyPayment(HttpServletRequest request, Map<String, Object> body) {
        PayerIdentity payer = requireAuthenticatedPayer(request);
        String keySecret = requireKeySecret();

        String orderId = nonBlank(str(body.get("razorpay_order_id")), str(body.get("razorpayOrderId"))).trim();
        String paymentId = nonBlank(str(body.get("razorpay_payment_id")), str(body.get("razorpayPaymentId"))).trim();
        String signature = nonBlank(str(body.get("razorpay_signature")), str(body.get("razorpaySignature"))).trim();

        if (orderId.isBlank() || paymentId.isBlank() || signature.isBlank()) {
            return Map.of(
                    "verified", false,
                    "status", "INVALID_REQUEST",
                    "message", "razorpay_order_id, razorpay_payment_id, and razorpay_signature are required."
            );
        }

        RazorpayPaymentTransaction tx = transactionRepository.findByRazorpayOrderId(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Razorpay order not found."));

        payer = requireAuthenticatedPayer(request, tx.getModuleType());
        assertOwnership(payer, tx);

        if ("PAID".equalsIgnoreCase(tx.getStatus())) {
            if (!paymentId.equals(tx.getRazorpayPaymentId())) {
                return Map.of(
                        "verified", false,
                        "status", "CONFLICT",
                        "message", "Order is already settled with a different Razorpay payment ID."
                );
            }
            return buildVerifyResponse(tx, true, "Payment already verified.", Map.of("alreadySettled", true));
        }

        String signedPayload = orderId + "|" + paymentId;
        if (!verifyHmacSha256Signature(signedPayload, signature, keySecret)) {
            tx.setRazorpayPaymentId(paymentId);
            tx.setRazorpaySignature(signature);
            tx.setStatus("SIGNATURE_MISMATCH");
            tx.setFailureReason("HMAC-SHA256 payment signature verification failed.");
            tx.setUpdatedAt(LocalDateTime.now());
            transactionRepository.save(tx);
            return Map.of(
                    "verified", false,
                    "status", "SIGNATURE_MISMATCH",
                    "orderId", orderId,
                    "internalTxnRef", tx.getInternalTxnRef(),
                    "message", "Invalid Razorpay payment signature. Verification rejected."
            );
        }

        tx.setRazorpayPaymentId(paymentId);
        tx.setRazorpaySignature(signature);
        tx.setStatus("PAID");
        tx.setFailureReason(null);
        tx.setVerifiedAt(LocalDateTime.now());
        tx.setUpdatedAt(LocalDateTime.now());
        Map<String, Object> metadata = parseJsonMap(tx.getMetadataJson());
        String resolvedMethod = resolvePaymentMethodFromGatewayOrMetadata(keySecret, keyId(), paymentId, metadata, tx.getPaymentMethod());
        if (!resolvedMethod.isBlank()) {
            tx.setPaymentMethod(truncate(resolvedMethod, 40));
        }
        RazorpayPaymentTransaction savedTx = transactionRepository.save(tx);

        Object fulfillmentResult = executeDomainFulfillment(payer, savedTx, metadata);

        return buildVerifyResponse(savedTx, true, "Payment verified successfully via Razorpay.", fulfillmentResult);
    }

    @Transactional
    public Map<String, Object> recordFailure(HttpServletRequest request, Map<String, Object> body) {
        PayerIdentity payer = requireAuthenticatedPayer(request);
        String orderId = nonBlank(str(body.get("razorpay_order_id")), str(body.get("orderId"))).trim();
        String reason = nonBlank(str(body.get("reason")), str(body.get("description")));
        String paymentId = nonBlank(str(body.get("razorpay_payment_id")), str(body.get("paymentId"))).trim();
        if (orderId.isBlank()) {
            return Map.of("recorded", false);
        }
        RazorpayPaymentTransaction tx = transactionRepository.findByRazorpayOrderId(orderId).orElse(null);
        if (tx == null) {
            return Map.of("recorded", false);
        }
        assertOwnership(payer, tx);
        if (!"PAID".equalsIgnoreCase(tx.getStatus())) {
            tx.setStatus("FAILED");
            if (!paymentId.isBlank()) tx.setRazorpayPaymentId(paymentId);
            tx.setFailureReason(truncate(nonBlank(reason, "Payment failed or cancelled by user."), 490));
            tx.setUpdatedAt(LocalDateTime.now());
            transactionRepository.save(tx);
            if ("FACE_REQUEST_PAYMENT".equalsIgnoreCase(tx.getModuleType()) && faceRequestPaymentCallback != null) {
                faceRequestPaymentCallback.onRazorpayPaymentFailed(tx, tx.getFailureReason());
            }
        }
        return toTransactionMap(tx);
    }

    @Transactional
    public Map<String, Object> handleWebhook(String rawBody, String signatureHeader) {
        return handleWebhook(rawBody, signatureHeader, null);
    }

    @Transactional
    public Map<String, Object> handleWebhook(String rawBody, String signatureHeader, String eventIdHeader) {
        String webhookSecret = resolveWebhookSecretOptional();
        if (webhookSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "RAZORPAY_WEBHOOK_SECRET is not configured on the server.");
        }
        if (signatureHeader == null || signatureHeader.isBlank()
                || !verifyHmacSha256Signature(rawBody, signatureHeader.trim(), webhookSecret)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid Razorpay webhook signature.");
        }

        Map<String, Object> root = parseJsonMap(rawBody);
        String event = str(root.get("event"));
        Map<String, Object> payload = asMap(root.get("payload"));
        Map<String, Object> paymentWrapper = asMap(payload.get("payment"));
        Map<String, Object> paymentEntity = asMap(paymentWrapper.get("entity"));
        Map<String, Object> refundWrapper = asMap(payload.get("refund"));
        Map<String, Object> refundEntity = asMap(refundWrapper.get("entity"));

        String orderId = str(paymentEntity.get("order_id"));
        String paymentId = nonBlank(str(paymentEntity.get("id")), str(refundEntity.get("payment_id")));
        String refundId = str(refundEntity.get("id"));
        String errorDescription = str(paymentEntity.get("error_description"));
        String method = nonBlank(str(paymentEntity.get("method")), "").toUpperCase(Locale.ROOT);

        String entityId = nonBlank(refundId, nonBlank(paymentId, orderId));
        String eventKey = (eventIdHeader != null && !eventIdHeader.isBlank())
                ? truncate(eventIdHeader.trim(), 155)
                : truncate(event + ":" + entityId + ":" + sha256Hex(rawBody).substring(0, 16), 155);

        if (webhookLogRepository != null && webhookLogRepository.findByEventKey(eventKey).isPresent()) {
            return Map.of("received", true, "duplicate", true, "event", event, "eventKey", eventKey);
        }

        String processingStatus = "PROCESSED";
        String processingNote = "Handled webhook event " + event;

        if ("refund.processed".equalsIgnoreCase(event) || "refund.created".equalsIgnoreCase(event)) {
            long refundPaise = refundEntity.get("amount") != null
                    ? parseLongOrZero(refundEntity.get("amount")) : 0L;
            String refStatus = nonBlank(str(refundEntity.get("status")), "processed");
            if (!paymentId.isBlank()) {
                transactionRepository.findByRazorpayPaymentId(paymentId).ifPresent(tx -> {
                    tx.setRefundId(truncate(refundId, 80));
                    tx.setRefundStatus(truncate(refStatus.toUpperCase(Locale.ROOT), 40));
                    BigDecimal refInr = BigDecimal.valueOf(refundPaise).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                    BigDecimal prevRef = tx.getRefundedAmountInr() != null ? tx.getRefundedAmountInr() : BigDecimal.ZERO;
                    BigDecimal updatedRef = prevRef.max(refInr);
                    tx.setRefundedAmountInr(updatedRef);
                    if (tx.getAmountInr() != null && updatedRef.compareTo(tx.getAmountInr()) >= 0) {
                        tx.setStatus("REFUNDED");
                    } else if (updatedRef.compareTo(BigDecimal.ZERO) > 0) {
                        tx.setStatus("PARTIALLY_REFUNDED");
                    }
                    tx.setLastWebhookEvent(truncate(event, 80));
                    tx.setWebhookPayloadJson(truncate(rawBody, 4000));
                    tx.setUpdatedAt(LocalDateTime.now());
                    transactionRepository.save(tx);
                });
            }
            if (faceRequestPaymentCallback != null && !paymentId.isBlank()) {
                faceRequestPaymentCallback.onRazorpayRefundProcessed(paymentId, refundId, refundPaise, refStatus, rawBody);
            }
        } else if (!orderId.isBlank()) {
            transactionRepository.findByRazorpayOrderId(orderId).ifPresent(tx -> {
                tx.setWebhookEventId(truncate(event + ":" + paymentId, 118));
                tx.setLastWebhookEvent(truncate(event, 80));
                tx.setWebhookPayloadJson(truncate(rawBody, 4000));
                if (!method.isBlank()) {
                    tx.setPaymentMethod(truncate(method, 40));
                }
                if ("payment.captured".equalsIgnoreCase(event) || "order.paid".equalsIgnoreCase(event)) {
                    boolean newlyCaptured = !"PAID".equalsIgnoreCase(tx.getStatus());
                    if (newlyCaptured) {
                        tx.setStatus("PAID");
                        tx.setRazorpayPaymentId(paymentId);
                        tx.setFailureReason(null);
                        tx.setVerifiedAt(LocalDateTime.now());
                    }
                    tx.setUpdatedAt(LocalDateTime.now());
                    RazorpayPaymentTransaction saved = transactionRepository.save(tx);
                    if ("FACE_REQUEST_PAYMENT".equalsIgnoreCase(saved.getModuleType()) && faceRequestPaymentCallback != null) {
                        faceRequestPaymentCallback.onRazorpayPaymentCaptured(saved, saved.getPaymentMethod());
                    }
                } else if ("payment.failed".equalsIgnoreCase(event) && !"PAID".equalsIgnoreCase(tx.getStatus())) {
                    tx.setStatus("FAILED");
                    if (!paymentId.isBlank()) tx.setRazorpayPaymentId(paymentId);
                    tx.setFailureReason(truncate(nonBlank(errorDescription, "Webhook reported payment.failed"), 490));
                    tx.setUpdatedAt(LocalDateTime.now());
                    RazorpayPaymentTransaction saved = transactionRepository.save(tx);
                    if ("FACE_REQUEST_PAYMENT".equalsIgnoreCase(saved.getModuleType()) && faceRequestPaymentCallback != null) {
                        faceRequestPaymentCallback.onRazorpayPaymentFailed(saved, saved.getFailureReason());
                    }
                } else {
                    tx.setUpdatedAt(LocalDateTime.now());
                    transactionRepository.save(tx);
                }
            });
        } else {
            processingNote = "No matching order_id/payment_id in payload";
        }

        if (webhookLogRepository != null) {
            RazorpayWebhookLog whLog = new RazorpayWebhookLog();
            whLog.setEventKey(eventKey);
            whLog.setEventName(truncate(nonBlank(event, "unknown"), 80));
            whLog.setRazorpayOrderId(truncate(orderId, 80));
            whLog.setRazorpayPaymentId(truncate(paymentId, 80));
            whLog.setRazorpayRefundId(truncate(refundId, 80));
            whLog.setVerifiedSignature(true);
            whLog.setProcessingStatus(processingStatus);
            whLog.setProcessingNote(truncate(processingNote, 500));
            whLog.setPayloadJson(truncate(rawBody, 4000));
            whLog.setReceivedAt(LocalDateTime.now());
            webhookLogRepository.save(whLog);
        }

        return Map.of("received", true, "event", event, "eventKey", eventKey);
    }

    public List<Map<String, Object>> listMyTransactions(HttpServletRequest request) {
        PayerIdentity payer = requireAuthenticatedPayer(request);
        List<RazorpayPaymentTransaction> list;
        if (payer.user() != null && payer.user().getRole() == UserRole.ADMIN) {
            list = transactionRepository.findTop100ByOrderByIdDesc();
        } else if (payer.user() != null && payer.company() != null) {
            Map<Long, RazorpayPaymentTransaction> merged = new LinkedHashMap<>();
            for (RazorpayPaymentTransaction t : transactionRepository.findByPayerUserIdOrderByIdDesc(payer.user().getId())) {
                merged.put(t.getId(), t);
            }
            for (RazorpayPaymentTransaction t : transactionRepository.findByPayerCompanyIdOrderByIdDesc(payer.company().getId())) {
                merged.put(t.getId(), t);
            }
            list = merged.values().stream()
                    .sorted(Comparator.comparing(RazorpayPaymentTransaction::getId).reversed())
                    .toList();
        } else if (payer.company() != null) {
            list = transactionRepository.findByPayerCompanyIdOrderByIdDesc(payer.company().getId());
        } else {
            list = transactionRepository.findByPayerUserIdOrderByIdDesc(payer.user().getId());
        }
        return list.stream().map(this::toTransactionMap).toList();
    }

    public Map<String, Object> toTransactionMap(RazorpayPaymentTransaction t) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", t.getId());
        m.put("internalTxnRef", t.getInternalTxnRef());
        m.put("razorpayOrderId", t.getRazorpayOrderId());
        m.put("razorpayPaymentId", t.getRazorpayPaymentId());
        m.put("moduleType", t.getModuleType());
        m.put("referenceId", t.getReferenceId());
        m.put("payerRole", t.getPayerRole());
        m.put("payerName", t.getPayerName());
        m.put("payerEmail", t.getPayerEmail());
        m.put("amountInr", t.getAmountInr());
        m.put("amountPaise", t.getAmountPaise());
        m.put("currency", t.getCurrency());
        m.put("receipt", t.getReceipt());
        m.put("paymentMethod", t.getPaymentMethod());
        m.put("paymentRequestId", t.getPaymentRequestId());
        m.put("faceRequestId", t.getFaceRequestId());
        m.put("refundId", t.getRefundId());
        m.put("refundedAmountInr", t.getRefundedAmountInr());
        m.put("refundStatus", t.getRefundStatus());
        m.put("lastWebhookEvent", t.getLastWebhookEvent());
        m.put("status", t.getStatus());
        m.put("failureReason", t.getFailureReason());
        m.put("createdAt", t.getCreatedAt());
        m.put("verifiedAt", t.getVerifiedAt());
        return m;
    }

    public static boolean verifyHmacSha256Signature(String payload, String hexSignature, String secret) {
        if (payload == null || hexSignature == null || secret == null || secret.isBlank()) {
            return false;
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String expectedHex = HexFormat.of().formatHex(digest);
            return MessageDigest.isEqual(
                    expectedHex.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8),
                    hexSignature.trim().toLowerCase(Locale.ROOT).getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception ex) {
            return false;
        }
    }

    // ==================== AUTHORITATIVE AMOUNT & FULFILLMENT ====================

    private BigDecimal resolveAuthoritativeAmount(
            PayerIdentity payer,
            String moduleType,
            Map<String, Object> metadata,
            BigDecimal requestedAmount
    ) {
        return switch (moduleType) {
            case "SUBSCRIPTION" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session required for subscription.");
                }
                Long planId = parseLong(metadata.get("planId"));
                if (planId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.planId is required.");
                }
                SubscriptionPlan plan = subscriptionService.validatePlanSelection(payer.user(), planId);
                String cycle = SubscriptionService.normalizeBillingCycle(str(metadata.get("billingCycle")));
                BigDecimal base = "ANNUAL".equals(cycle) && plan.getAnnualPrice() != null
                        ? plan.getAnnualPrice()
                        : SubscriptionService.computeCyclePrice(plan.getMonthlyPrice(), cycle);
                BigDecimal taxPct = plan.getTaxPercent() == null ? new BigDecimal("18.00") : plan.getTaxPercent();
                BigDecimal tax = base.multiply(taxPct).divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP);
                yield base.add(tax).setScale(2, RoundingMode.HALF_UP);
            }
            case "INVESTOR_SUBSCRIPTION" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required.");
                }
                String tier = nonBlank(str(metadata.get("subscriptionTier")), str(metadata.get("tier"))).toUpperCase(Locale.ROOT);
                if (!"PRO".equals(tier) && !"ENTERPRISE".equals(tier)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported investor subscription tier: " + tier);
                }
                BigDecimal fallback = "ENTERPRISE".equals(tier) ? new BigDecimal("14999.00") : new BigDecimal("3999.00");
                yield subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.INVESTOR, tier)
                        .map(SubscriptionPlan::getMonthlyPrice)
                        .filter(p -> p != null && p.compareTo(BigDecimal.ZERO) > 0)
                        .map(p -> p.setScale(2, RoundingMode.HALF_UP))
                        .orElse(fallback);
            }
            case "BRAND_PROMOTION", "SPOTLIGHT_PROMOTION" -> {
                String pkg = nonBlank(str(metadata.get("packageCode")), str(metadata.get("promotionPackage"))).toUpperCase(Locale.ROOT);
                if ("SPOTLIGHT_7D".equals(pkg)) {
                    yield new BigDecimal("1499.00");
                }
                if ("PROMO_30D".equals(pkg)) {
                    yield new BigDecimal("4999.00");
                }
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported promotion packageCode. Use SPOTLIGHT_7D or PROMO_30D.");
            }
            case "BRAND_SUBSCRIPTION" -> {
                String tier = nonBlank(str(metadata.get("subscriptionTier")), str(metadata.get("planType")));
                PlanType plan = com.talentplatform.brand.controller.BrandPortalController.parsePlanType(tier);
                String cycle = plan.isAdsPlan()
                        ? SubscriptionService.normalizeBillingCycle(str(metadata.get("billingCycle")))
                        : "MONTHLY";
                SubscriptionPlan dbBrandPlan = subscriptionPlanRepository
                        .findByDashboardRoleAndTier(UserRole.BRAND, plan.name())
                        .orElse(null);
                BigDecimal monthlyBase = (dbBrandPlan != null && dbBrandPlan.getMonthlyPrice() != null && dbBrandPlan.getMonthlyPrice().compareTo(BigDecimal.ZERO) > 0)
                        ? dbBrandPlan.getMonthlyPrice().setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.valueOf(plan.getMonthlyPriceInr());
                BigDecimal annualBase = (dbBrandPlan != null && dbBrandPlan.getAnnualPrice() != null && dbBrandPlan.getAnnualPrice().compareTo(BigDecimal.ZERO) > 0)
                        ? dbBrandPlan.getAnnualPrice().setScale(2, RoundingMode.HALF_UP)
                        : BigDecimal.valueOf(plan.getAnnualPriceInr());
                BigDecimal base;
                if ("ANNUAL".equals(cycle) && annualBase.compareTo(BigDecimal.ZERO) > 0) {
                    base = annualBase;
                } else if ("QUARTERLY".equals(cycle) || "HALF_YEARLY".equals(cycle)) {
                    base = SubscriptionService.computeCyclePrice(monthlyBase, cycle);
                } else {
                    base = monthlyBase;
                }
                BigDecimal tax = base.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP);
                yield base.add(tax).setScale(2, RoundingMode.HALF_UP);
            }
            case "BRAND_INVOICE" -> {
                Long invoiceId = parseLong(metadata.get("invoiceId"));
                if (invoiceId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.invoiceId is required.");
                }
                PaymentInvoice inv = brandInvoiceRepository.findById(invoiceId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand invoice not found."));
                yield inv.getTotalAmount() != null ? inv.getTotalAmount().setScale(2, RoundingMode.HALF_UP) : requestedAmount;
            }
            case "MOVIE_PROMO_ESCROW" -> {
                CastingCompany company = resolveCastingCompany(payer);
                Long requestId = parseLong(metadata.get("requestId"));
                if (requestId == null) requestId = parseLong(metadata.get("targetId"));
                if (requestId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.requestId is required.");
                }
                yield moviePromotionService.resolveEscrowAmount(company, requestId);
            }
            case "MOVIE_PROMO_BOOST" -> MoviePromotionService.BOOST_FEE_INR;
            case "BRAND_PROMO_ESCROW" -> {
                Long brandId = parseLong(metadata.get("brandId"));
                Long requestId = parseLong(metadata.get("requestId"));
                if (requestId == null) requestId = parseLong(metadata.get("targetId"));
                if (requestId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.requestId is required.");
                }
                yield brandPromotionService.resolveEscrowAmount(brandId, requestId);
            }
            case "BRAND_PROMO_BOOST" -> BrandPromotionService.BOOST_FEE_INR;
            case "MOVIE_TRANCHE_RELEASE" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required.");
                }
                Long dealId = parseLong(metadata.get("dealId"));
                String trancheId = str(metadata.get("trancheId"));
                if (dealId == null || trancheId.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.dealId and metadata.trancheId are required.");
                }
                yield investorWorkspaceService.resolveTrancheAmountForRazorpay(payer.user(), dealId, trancheId);
            }
            case "CASTING_PASS" -> {
                String passCode = str(metadata.get("passCode"));
                if (passCode.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.passCode is required.");
                }
                SubscriptionPass pass = subscriptionPassRepository.findByPassCode(passCode)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription pass not found."));
                int months = parseInt(metadata.get("durationMonths"), 1);
                BigDecimal[] breakdown = castingSubscriptionController.computePassBreakdown(pass, months);
                yield breakdown[2];
            }
            case "EVENT_PASS" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in as User or Professional before booking event passes.");
                }
                UserRole payerRole = payer.user().getRole();
                if (payerRole != UserRole.USER && payerRole != UserRole.ACTOR && payerRole != UserRole.INFLUENCER) {
                    throw new ResponseStatusException(
                            HttpStatus.FORBIDDEN,
                            "Event pass bookings are available from User or Professional accounts (current session: " + payerRole.getDisplayName() + ")."
                    );
                }
                int guestCount = Math.max(1, parseInt(metadata.get("guestCount"), 1));
                Long eventId = parseLong(metadata.get("targetId"));
                Event ev = eventId != null ? eventRepository.findById(eventId).orElse(null) : null;
                if (ev == null) {
                    throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found for pass booking.");
                }
                long activePasses = audienceBookingRepository.findByUserAccountOrderByIdDesc(payer.user()).stream()
                        .filter(b -> "EVENT_PASS".equalsIgnoreCase(b.getBookingType()) && !"CANCELLED_REFUNDED".equalsIgnoreCase(b.getStatus()))
                        .mapToLong(SubscriptionService::extractEventPassGuestCount)
                        .sum();
                long eventSoldPasses = audienceBookingRepository.findByBookingTypeIgnoreCaseAndTargetId("EVENT_PASS", ev.getId()).stream()
                        .filter(b -> !"CANCELLED_REFUNDED".equalsIgnoreCase(b.getStatus()))
                        .mapToLong(SubscriptionService::extractEventPassGuestCount)
                        .sum();
                subscriptionService.validateEventPassQuotaAndPriority(
                        payer.user(), ev, guestCount, activePasses, eventSoldPasses
                );
                if (ev.getPassPrice() != null && ev.getPassPrice().compareTo(BigDecimal.ZERO) > 0) {
                    yield ev.getPassPrice().multiply(BigDecimal.valueOf(guestCount)).setScale(2, RoundingMode.HALF_UP);
                }
                yield requestedAmount;
            }
            case "BRAND_PRO_PAYMENT", "EVENT_PRO_PAYMENT" -> {
                Long recId = parseLong(metadata.get("paymentRecordId"));
                if (recId != null) {
                    PlatformPaymentRecord pr = platformPaymentRepository.findById(recId).orElse(null);
                    if (pr != null) {
                        BigDecimal total = pr.getTotalAmount() != null ? pr.getTotalAmount() : BigDecimal.ZERO;
                        BigDecimal paid = pr.getPaidAmount() != null ? pr.getPaidAmount() : BigDecimal.ZERO;
                        BigDecimal rem = pr.getPendingAmount() != null ? pr.getPendingAmount() : total.subtract(paid).max(BigDecimal.ZERO);
                        if (rem.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment record is already settled in full.");
                        }
                        BigDecimal gstDue = paid.compareTo(BigDecimal.ZERO) == 0
                                ? total.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;
                        BigDecimal maxWithGst = rem.add(gstDue).setScale(2, RoundingMode.HALF_UP);
                        if (requestedAmount != null && requestedAmount.compareTo(BigDecimal.ZERO) > 0) {
                            if (requestedAmount.compareTo(maxWithGst) > 0) {
                                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                        "Payment amount (₹" + requestedAmount + ") exceeds the remaining contract balance with 18% GST (₹" + maxWithGst + ").");
                            }
                            yield requestedAmount.setScale(2, RoundingMode.HALF_UP);
                        }
                        yield maxWithGst;
                    }
                }
                yield requestedAmount;
            }
            case "ORGANIZER_PAYMENT" -> {
                Long recId = parseLong(metadata.get("paymentRecordId"));
                if (recId != null && eventPaymentRecordRepository != null) {
                    com.example.demo.model.EventPaymentRecord rec = eventPaymentRecordRepository.findById(recId).orElse(null);
                    if (rec != null) {
                        BigDecimal total = rec.getBookingAmount() != null ? rec.getBookingAmount() : BigDecimal.ZERO;
                        BigDecimal paid = rec.getPaidAmount() != null ? rec.getPaidAmount() : BigDecimal.ZERO;
                        BigDecimal rem = rec.getRemainingBalance() != null ? rec.getRemainingBalance() : total.subtract(paid).max(BigDecimal.ZERO);
                        if (rem.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "This payment record is already settled in full.");
                        }
                        BigDecimal gstDue = paid.compareTo(BigDecimal.ZERO) == 0
                                ? total.multiply(new BigDecimal("0.18")).setScale(2, RoundingMode.HALF_UP)
                                : BigDecimal.ZERO;
                        BigDecimal maxWithGst = rem.add(gstDue).setScale(2, RoundingMode.HALF_UP);
                        if (requestedAmount != null && requestedAmount.compareTo(BigDecimal.ZERO) > 0) {
                            if (requestedAmount.compareTo(maxWithGst) > 0) {
                                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                        "Payment amount (₹" + requestedAmount + ") exceeds the remaining contract balance with 18% GST (₹" + maxWithGst + ").");
                            }
                            yield requestedAmount.setScale(2, RoundingMode.HALF_UP);
                        }
                        yield maxWithGst;
                    }
                }
                yield requestedAmount;
            }
            case "CASTING_EXPENSE" -> {
                CastingCompany company = resolveCastingCompany(payer);
                Long expId = parseLong(metadata.get("expenseId"));
                if (expId == null) expId = parseLong(metadata.get("targetId"));
                if (expId != null) {
                    ProductionExpense ex = company != null
                            ? productionExpenseRepository.findByIdAndCompanyId(expId, company.getId()).orElse(null)
                            : productionExpenseRepository.findById(expId).orElse(null);
                    if (ex != null) {
                        String st = ex.getPaymentStatus() == null ? "" : ex.getPaymentStatus().trim().toUpperCase(Locale.ROOT);
                        if ("PAID".equals(st) || "REIMBURSED".equals(st)) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "This expense/payment is already settled in full.");
                        }
                        if (ex.getAmountInr() != null && ex.getAmountInr().compareTo(BigDecimal.ZERO) > 0) {
                            BigDecimal base = ex.getAmountInr().setScale(2, RoundingMode.HALF_UP);
                            BigDecimal gstAmount = parseDecimal(metadata.get("gstAmount"));
                            if (gstAmount != null && gstAmount.compareTo(BigDecimal.ZERO) > 0 && requestedAmount != null && requestedAmount.compareTo(base) > 0) {
                                BigDecimal maxAllowed = base.add(gstAmount).setScale(2, RoundingMode.HALF_UP);
                                if (requestedAmount.compareTo(maxAllowed) <= 0) {
                                    yield requestedAmount.setScale(2, RoundingMode.HALF_UP);
                                }
                            }
                            yield base;
                        }
                    }
                }
                yield requestedAmount;
            }
            case "CATEGORY_VENDOR_INVOICE" -> {
                Long invoiceId = parseLong(metadata.get("invoiceId"));
                if (invoiceId != null) {
                    CategoryVendorInvoice inv = categoryInvoiceRepository.findById(invoiceId).orElse(null);
                    if (inv != null) {
                        BigDecimal total = inv.getTotalAmount() != null ? inv.getTotalAmount() : BigDecimal.ZERO;
                        BigDecimal paid = inv.getPaidAmount() != null ? inv.getPaidAmount() : BigDecimal.ZERO;
                        BigDecimal rem = total.subtract(paid).max(BigDecimal.ZERO);
                        if (rem.compareTo(BigDecimal.ZERO) <= 0) {
                            throw new ResponseStatusException(HttpStatus.CONFLICT, "This vendor invoice is already settled in full.");
                        }
                        if (requestedAmount != null && requestedAmount.compareTo(BigDecimal.ZERO) > 0) {
                            if (requestedAmount.compareTo(rem) > 0) {
                                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                        "Payment amount (₹" + requestedAmount + ") exceeds the remaining invoice balance (₹" + rem + ").");
                            }
                            yield requestedAmount.setScale(2, RoundingMode.HALF_UP);
                        }
                        yield rem.setScale(2, RoundingMode.HALF_UP);
                    }
                }
                yield requestedAmount;
            }
            case "FACE_REQUEST_PAYMENT" -> {
                if (payer.user() == null || payer.user().getRole() != UserRole.PRODUCTION_HOUSE) {
                    throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the Production House can pay this Payment Request.");
                }
                if (faceRequestPaymentCallback == null) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Face Request Payment service unavailable.");
                }
                Long prId = parseLong(metadata.get("paymentRequestId"));
                if (prId == null) prId = parseLong(metadata.get("referenceId"));
                if (prId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "metadata.paymentRequestId is required.");
                }
                yield faceRequestPaymentCallback.resolveAuthoritativePayableInr(payer.user().getId(), prId);
            }
            default -> requestedAmount;
        };
    }

    private Object executeDomainFulfillment(
            PayerIdentity payer,
            RazorpayPaymentTransaction tx,
            Map<String, Object> metadata
    ) {
        String module = tx.getModuleType() == null ? "GENERAL" : tx.getModuleType().toUpperCase(Locale.ROOT);
        return switch (module) {
            case "SUBSCRIPTION" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session required.");
                }
                Long planId = parseLong(metadata.get("planId"));
                String cycle = nonBlank(str(metadata.get("billingCycle")), "MONTHLY");
                Map<String, Object> subRes = subscriptionService.activateVerifiedSubscription(
                        payer.user(), planId, cycle, tx.getRazorpayPaymentId()
                );
                if (payer.user().getRole() == UserRole.INVESTOR) {
                    String planTier = str(subRes.get("tier")).toUpperCase(Locale.ROOT);
                    if ("PRO".equals(planTier) || "ENTERPRISE".equals(planTier)) {
                        int days = "ANNUAL".equalsIgnoreCase(cycle) ? 365 : 30;
                        investorWorkspaceService.activateVerifiedInvestorSubscription(
                                payer.user(), planTier, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(), tx.getAmountInr(), days
                        );
                    }
                }
                yield subRes;
            }
            case "INVESTOR_SUBSCRIPTION" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required.");
                }
                String tier = nonBlank(str(metadata.get("subscriptionTier")), str(metadata.get("tier"))).toUpperCase(Locale.ROOT);
                if (!"PRO".equals(tier) && !"ENTERPRISE".equals(tier)) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported investor subscription tier: " + tier);
                }
                String cycle = "ANNUAL".equalsIgnoreCase(str(metadata.get("billingCycle"))) ? "ANNUAL" : "MONTHLY";
                int durationDays = "ANNUAL".equals(cycle) ? 365 : 30;
                subscriptionPlanRepository.findByDashboardRoleAndTier(UserRole.INVESTOR, tier).ifPresent(plan ->
                        subscriptionService.activateVerifiedSubscription(payer.user(), plan.getId(), cycle, tx.getRazorpayPaymentId())
                );
                yield investorWorkspaceService.activateVerifiedInvestorSubscription(
                        payer.user(), tier, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(), tx.getAmountInr(), durationDays
                );
            }
            case "BRAND_PROMOTION", "SPOTLIGHT_PROMOTION" -> {
                String pkg = nonBlank(str(metadata.get("packageCode")), str(metadata.get("promotionPackage"))).toUpperCase(Locale.ROOT);
                int days = "PROMO_30D".equals(pkg) ? 30 : ("SPOTLIGHT_7D".equals(pkg) ? 7 : 0);
                if (days <= 0) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported promotion packageCode.");
                }
                String targetType = nonBlank(str(metadata.get("targetType")), "").toUpperCase(Locale.ROOT);
                Long projectId = parseLong(metadata.get("projectId"));
                if (projectId == null) projectId = parseLong(metadata.get("targetId"));
                CastingCompany company = resolveCastingCompany(payer);
                yield investorWorkspaceService.activateVerifiedPromotion(
                        payer.user(), company, targetType, projectId, pkg, days,
                        tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(), tx.getAmountInr()
                );
            }
            case "BRAND_SUBSCRIPTION" -> {
                Long brandId = parseLong(metadata.get("brandId"));
                String tier = nonBlank(str(metadata.get("subscriptionTier")), str(metadata.get("planType")));
                PlanType plan = com.talentplatform.brand.controller.BrandPortalController.parsePlanType(tier);
                String cycle = plan.isAdsPlan()
                        ? SubscriptionService.normalizeBillingCycle(str(metadata.get("billingCycle")))
                        : "MONTHLY";
                BrandProfile profile = brandId != null
                        ? brandProfileRepository.findById(brandId).orElse(null)
                        : (payer.email().isBlank() ? null : brandProfileRepository.findByAccountEmailIgnoreCase(payer.email()).orElse(null));
                if (profile != null) {
                    profile.setPlanType(plan);
                    profile.setBillingCycle(cycle);
                    profile.setSubscriptionSelected(true);
                    int lockMonths = switch (cycle) {
                        case "QUARTERLY" -> 3;
                        case "HALF_YEARLY" -> 6;
                        case "ANNUAL" -> 12;
                        default -> 1;
                    };
                    profile.setSubscriptionLockedUntil(LocalDateTime.now().plusMonths(lockMonths));
                    BrandProfile savedProfile = brandProfileRepository.save(profile);
                    if (payer.user() != null) {
                        vendorNotificationRepository.save(new VendorNotification(
                                payer.user(),
                                "Brand Plan Activated (" + plan.name() + " · " + cycle + ")",
                                "Payment " + tx.getRazorpayPaymentId() + " (₹" + tx.getAmountInr() + ") verified via Razorpay.",
                                "RAZORPAY_PAYMENT",
                                tx.getId()
                        ));
                    }
                    yield Map.of(
                            "brandId", savedProfile.getId(),
                            "planType", plan.name(),
                            "subscriptionTier", plan.name(),
                            "billingCycle", savedProfile.getBillingCycle(),
                            "subscriptionSelected", true,
                            "subscriptionLockedUntil", savedProfile.getSubscriptionLockedUntil().toString()
                    );
                }
                yield Map.of("planType", plan.name(), "billingCycle", cycle);
            }
            case "BRAND_INVOICE" -> {
                Long invoiceId = parseLong(metadata.get("invoiceId"));
                if (invoiceId == null) invoiceId = tx.getReferenceId();
                if (invoiceId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "invoiceId is required.");
                }
                PaymentInvoice inv = brandInvoiceRepository.findById(invoiceId)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand invoice not found."));
                inv.setStatus("PAID");
                PaymentInvoice savedInv = brandInvoiceRepository.save(inv);
                if (payer.user() != null) {
                    vendorNotificationRepository.save(new VendorNotification(
                            payer.user(),
                            "Brand Invoice Paid: " + savedInv.getInvoiceNumber(),
                            "Payment " + tx.getRazorpayPaymentId() + " (₹" + tx.getAmountInr() + ") verified via Razorpay.",
                            "RAZORPAY_PAYMENT",
                            savedInv.getId()
                    ));
                }
                yield Map.of("invoiceId", savedInv.getId(), "invoiceNumber", savedInv.getInvoiceNumber(), "status", savedInv.getStatus());
            }
            case "CASTING_PASS" -> {
                CastingCompany company = resolveCastingCompany(payer);
                if (company == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Casting Company session required.");
                }
                String passCode = str(metadata.get("passCode"));
                int months = parseInt(metadata.get("durationMonths"), 1);
                String chosenMethod = formatPaymentMethodLabel(metadata.get("paymentMethod"), 50);
                SubscriptionPass pass = subscriptionPassRepository.findByPassCode(passCode)
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Subscription pass not found."));
                yield castingSubscriptionController.activatePassForCompany(
                        company, pass, months, chosenMethod, tx.getRazorpayPaymentId()
                );
            }
            case "EVENT_PASS" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session required.");
                }
                Long targetId = parseLong(metadata.get("targetId"));
                if (targetId == null) targetId = tx.getReferenceId() != null ? tx.getReferenceId() : 0L;
                UserAudienceBooking booking = new UserAudienceBooking();
                booking.setBookingCode("BK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
                booking.setUserAccount(payer.user());
                booking.setBookingType("EVENT_PASS");
                booking.setTargetId(targetId);
                booking.setTitle(truncate(nonBlank(str(metadata.get("title")), "Event Pass"), 180));
                booking.setVenueOrHost(truncate(str(metadata.get("venueOrHost")), 180));
                booking.setScheduledSlot(truncate(str(metadata.get("scheduledSlot")), 120));
                booking.setAmount(tx.getAmountInr());
                String priorityLevel = subscriptionService.resolveEventBookingPriority(payer.user());
                if ("LOCKED".equals(priorityLevel)) priorityLevel = "STANDARD";
                booking.setStatus("CONFIRMED");
                booking.setTicketCode("EW-PASS-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT));
                booking.setPriorityLevel(priorityLevel);
                String metaNotes = str(metadata.get("notes"));
                booking.setNotes(truncate((metaNotes.isBlank() ? "" : metaNotes + " | ") + "Razorpay Payment ID: " + tx.getRazorpayPaymentId(), 4000));
                booking.setCreatedAt(LocalDateTime.now());
                UserAudienceBooking savedBooking = audienceBookingRepository.save(booking);

                vendorNotificationRepository.save(new VendorNotification(
                        payer.user(),
                        "Event Pass Confirmed: " + savedBooking.getBookingCode(),
                        "Pass " + savedBooking.getTicketCode() + " paid (₹" + tx.getAmountInr()
                                + ") via Razorpay Ref " + tx.getRazorpayPaymentId() + ".",
                        "USER_BOOKING",
                        savedBooking.getId()
                ));

                if (targetId > 0) {
                    eventRepository.findById(targetId).ifPresent(ev -> {
                        if (ev.getOrganizer() != null) {
                            recordPlatformSettlement(
                                    "EVENT_BOOKING", savedBooking.getId(), payer.user(), ev.getOrganizer(),
                                    tx.getAmountInr(), tx.getRazorpayPaymentId(),
                                    "Event pass booking for " + ev.getEventName()
                            );
                        }
                    });
                }
                yield Map.of(
                        "bookingId", savedBooking.getId(),
                        "bookingCode", savedBooking.getBookingCode(),
                        "ticketCode", savedBooking.getTicketCode(),
                        "priorityLevel", priorityLevel,
                        "priorityLabel", subscriptionService.resolveEventBookingPriorityLabel(priorityLevel)
                );
            }
            case "INVESTOR_COMMITMENT" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required.");
                }
                Long dealId = parseLong(metadata.get("dealId"));
                Long projectId = parseLong(metadata.get("projectId"));
                if (dealId != null) {
                    Map<String, Object> stageBody = new LinkedHashMap<>();
                    stageBody.put("dealStage", "COMMITTED");
                    stageBody.put("committedAmount", tx.getAmountInr());
                    stageBody.put("incrementCommitment", Boolean.TRUE);
                    String baseNotes = str(metadata.get("notes"));
                    stageBody.put("notes", (baseNotes.isBlank() ? "" : baseNotes + " | ") + "Razorpay Paid: " + tx.getRazorpayPaymentId());
                    yield investorWorkspaceService.updateDealStage(payer.user(), dealId, stageBody);
                }
                if (projectId != null) {
                    Map<String, Object> commitBody = new LinkedHashMap<>();
                    commitBody.put("commitFunds", true);
                    commitBody.put("dealStage", "COMMITTED");
                    commitBody.put("committedAmount", tx.getAmountInr());
                    commitBody.put("incrementCommitment", Boolean.TRUE);
                    commitBody.put("agreedTerms", str(metadata.get("agreedTerms")));
                    String baseNotes = str(metadata.get("notes"));
                    commitBody.put("notes", (baseNotes.isBlank() ? "" : baseNotes + " | ") + "Razorpay Paid: " + tx.getRazorpayPaymentId());
                    yield investorWorkspaceService.expressInterestOrCommit(payer.user(), projectId, commitBody);
                }
                yield Map.of("razorpayPaymentId", tx.getRazorpayPaymentId());
            }
            case "ORGANIZER_PAYMENT" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Organizer session required.");
                }
                Long recId = parseLong(metadata.get("paymentRecordId"));
                if (recId == null) recId = tx.getReferenceId();
                Map<String, Object> body = new LinkedHashMap<>();
                if (recId != null) body.put("id", recId);
                BigDecimal baseAmt = parseDecimal(metadata.get("baseAmount"));
                BigDecimal paidInr = (baseAmt != null && baseAmt.compareTo(BigDecimal.ZERO) > 0)
                        ? baseAmt.setScale(2, RoundingMode.HALF_UP)
                        : tx.getAmountInr();
                body.put("paidAmount", paidInr);
                body.put("paymentStatus", "PAID");
                body.put("paymentMode", "RAZORPAY");
                body.put("isRazorpay", true);
                if (metadata.get("paymentType") != null) {
                    body.put("paymentType", String.valueOf(metadata.get("paymentType")));
                }
                body.put("notes", "Verified via Razorpay: " + tx.getRazorpayPaymentId());
                yield eventManagementService.recordPayment(payer.user(), body);
            }
            case "MOVIE_PROMO_ESCROW" -> {
                CastingCompany company = resolveCastingCompany(payer);
                Long reqId = parseLong(metadata.get("requestId"));
                if (reqId == null) reqId = tx.getReferenceId();
                if (reqId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "requestId is required.");
                }
                yield moviePromotionService.activateVerifiedEscrow(
                        company, reqId, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(), tx.getAmountInr()
                );
            }
            case "MOVIE_PROMO_BOOST" -> {
                CastingCompany company = resolveCastingCompany(payer);
                Long reqId = parseLong(metadata.get("requestId"));
                if (reqId == null) reqId = tx.getReferenceId();
                if (reqId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "requestId is required.");
                }
                yield moviePromotionService.activateVerifiedBoost(
                        company, reqId, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId()
                );
            }
            case "BRAND_PROMO_ESCROW" -> {
                Long brandId = parseLong(metadata.get("brandId"));
                Long reqId = parseLong(metadata.get("requestId"));
                if (reqId == null) reqId = tx.getReferenceId();
                if (reqId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "requestId is required.");
                }
                yield brandPromotionService.activateVerifiedEscrow(
                        brandId, reqId, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(), tx.getAmountInr()
                );
            }
            case "BRAND_PROMO_BOOST" -> {
                Long brandId = parseLong(metadata.get("brandId"));
                Long reqId = parseLong(metadata.get("requestId"));
                if (reqId == null) reqId = tx.getReferenceId();
                if (reqId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "requestId is required.");
                }
                yield brandPromotionService.activateVerifiedBoost(
                        brandId, reqId, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId()
                );
            }
            case "MOVIE_TRANCHE_RELEASE" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Investor session required.");
                }
                Long dealId = parseLong(metadata.get("dealId"));
                String trancheId = str(metadata.get("trancheId"));
                if (dealId == null || trancheId.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "dealId and trancheId are required.");
                }
                yield investorWorkspaceService.releaseTrancheViaRazorpay(
                        payer.user(), dealId, trancheId, tx.getRazorpayOrderId(), tx.getRazorpayPaymentId(), tx.getAmountInr()
                );
            }
            case "VENUE_BOOKING_PAYMENT" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vendor session required.");
                }
                Long venueBookingId = parseLong(metadata.get("venueBookingId"));
                if (venueBookingId == null) venueBookingId = parseLong(metadata.get("bookingId"));
                if (venueBookingId == null) venueBookingId = tx.getReferenceId();
                if (venueBookingId == null) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "venueBookingId is required.");
                }
                yield venueManagementService.recordVenueBookingRazorpayPayment(
                        payer.user(), venueBookingId, tx.getAmountInr(), tx.getRazorpayPaymentId()
                );
            }
            case "VENDOR_INVOICE" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Vendor session required.");
                }
                Long venueBookingId = parseLong(metadata.get("venueBookingId"));
                if (venueBookingId != null) {
                    yield venueManagementService.recordVenueBookingRazorpayPayment(
                            payer.user(), venueBookingId, tx.getAmountInr(), tx.getRazorpayPaymentId()
                    );
                }
                Long invoiceId = parseLong(metadata.get("invoiceId"));
                if (invoiceId == null) invoiceId = tx.getReferenceId();
                if (invoiceId != null) {
                    yield vendorPortalService.recordPayment(
                            payer.user(),
                            invoiceId,
                            new com.example.demo.dto.VendorDtos.PaymentRecordRequest(
                                    tx.getAmountInr(),
                                    "RAZORPAY",
                                    tx.getRazorpayPaymentId(),
                                    "Razorpay Standard Checkout verified payment",
                                    "PAID"
                            )
                    );
                }
                yield Map.of("razorpayPaymentId", tx.getRazorpayPaymentId());
            }
            case "CATEGORY_INVOICE" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User session required.");
                }
                Long invoiceId = parseLong(metadata.get("invoiceId"));
                if (invoiceId == null) invoiceId = tx.getReferenceId();
                if (invoiceId != null) {
                    CategoryVendorInvoice inv = categoryInvoiceRepository.findById(invoiceId)
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found."));
                    BigDecimal currentPaid = inv.getPaidAmount() == null ? BigDecimal.ZERO : inv.getPaidAmount();
                    BigDecimal updatedPaid = currentPaid.add(tx.getAmountInr());
                    inv.setPaidAmount(updatedPaid);
                    inv.setPaymentStatus(updatedPaid.compareTo(inv.getTotalAmount()) >= 0 ? "PAID" : "PARTIALLY_PAID");
                    inv.setNotes(truncate("Razorpay Ref: " + tx.getRazorpayPaymentId(), 500));
                    CategoryVendorInvoice saved = categoryInvoiceRepository.save(inv);
                    yield Map.of("invoiceId", saved.getId(), "paymentStatus", saved.getPaymentStatus(), "paidAmount", saved.getPaidAmount());
                }
                yield Map.of("razorpayPaymentId", tx.getRazorpayPaymentId());
            }
            case "CASTING_EXPENSE" -> {
                CastingCompany company = resolveCastingCompany(payer);
                Long expenseId = parseLong(metadata.get("expenseId"));
                if (expenseId == null) expenseId = tx.getReferenceId();
                if (company != null && expenseId != null) {
                    ProductionExpense ex = productionExpenseRepository.findByIdAndCompanyId(expenseId, company.getId())
                            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Expense not found."));
                    String targetStatus = str(metadata.get("targetStatus")).toUpperCase(Locale.ROOT);
                    if (!"ADVANCE_PAID".equals(targetStatus) && !"PARTIALLY_PAID".equals(targetStatus)) {
                        targetStatus = "PAID";
                    }
                    ex.setPaymentStatus(targetStatus);
                    ex.setPaymentMethod("RAZORPAY");
                    String prev = ex.getNotes() == null ? "" : ex.getNotes() + " | ";
                    ex.setNotes(prev + "Razorpay Paid ID: " + tx.getRazorpayPaymentId());
                    ProductionExpense saved = productionExpenseRepository.save(ex);
                    if (saved.getArtistId() != null) {
                        artistProfileRepository.findById(saved.getArtistId()).ifPresent(artist ->
                                notificationService.notifyActor(artist,
                                        "Actor Fee Paid via Razorpay: " + saved.getTitle(),
                                        company.getCompanyName() + " paid INR " + saved.getAmountInr()
                                                + " via Razorpay (Ref: " + tx.getRazorpayPaymentId() + ").",
                                        "ACTOR_PAYMENT_PAID",
                                        saved.getId()));
                    }
                    yield Map.of("expenseId", saved.getId(), "paymentStatus", saved.getPaymentStatus());
                }
                yield Map.of("razorpayPaymentId", tx.getRazorpayPaymentId());
            }
            case "BRAND_PAYMENT", "BRAND_ESCROW" -> {
                if (payer.user() == null) {
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Brand session required.");
                }
                Long recId = parseLong(metadata.get("campaignId"));
                if (recId == null) recId = tx.getReferenceId() != null ? tx.getReferenceId() : payer.user().getId();
                Long receiverId = parseLong(metadata.get("receiverId"));
                UserAccount receiver = receiverId != null
                        ? userAccountRepository.findById(receiverId).orElse(payer.user())
                        : payer.user();
                recordPlatformSettlement(
                        "BRAND_COLLABORATION", recId, payer.user(), receiver,
                        tx.getAmountInr(), tx.getRazorpayPaymentId(),
                        nonBlank(str(metadata.get("description")), "Brand campaign Razorpay settlement")
                );
                yield Map.of("razorpayPaymentId", tx.getRazorpayPaymentId(), "campaignId", recId);
            }
            case "FACE_REQUEST_PAYMENT" -> {
                if (faceRequestPaymentCallback != null) {
                    yield faceRequestPaymentCallback.onRazorpayPaymentCaptured(tx, tx.getPaymentMethod());
                }
                yield Map.of("razorpayPaymentId", tx.getRazorpayPaymentId());
            }
            default -> Map.of("razorpayPaymentId", tx.getRazorpayPaymentId());
        };
    }

    private void recordPlatformSettlement(
            String module,
            Long recordId,
            UserAccount payer,
            UserAccount receiver,
            BigDecimal amount,
            String razorpayPaymentId,
            String description
    ) {
        PlatformPaymentRecord rec = new PlatformPaymentRecord();
        rec.setTransactionReference(truncate(razorpayPaymentId, 40));
        rec.setRelatedModule(module);
        rec.setRelatedRecordId(recordId != null ? recordId : 0L);
        rec.setPayer(payer);
        rec.setReceiver(receiver);
        rec.setTotalAmount(amount);
        rec.setAdvanceAmount(amount);
        rec.setPaidAmount(amount);
        rec.setPendingAmount(BigDecimal.ZERO);
        rec.setPaymentMethod("RAZORPAY");
        rec.setPaymentDate(LocalDate.now());
        rec.setPaymentStatus("PAID");
        rec.setDescription(truncate(description, 500));
        rec.setCreatedAt(LocalDateTime.now());
        rec.setUpdatedAt(LocalDateTime.now());
        platformPaymentRepository.save(rec);
    }

    private Map<String, Object> buildVerifyResponse(
            RazorpayPaymentTransaction tx,
            boolean verified,
            String message,
            Object fulfillmentResult
    ) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("verified", verified);
        out.put("status", tx.getStatus());
        out.put("message", message);
        out.put("orderId", tx.getRazorpayOrderId());
        out.put("paymentId", tx.getRazorpayPaymentId());
        out.put("internalTxnRef", tx.getInternalTxnRef());
        out.put("moduleType", tx.getModuleType());
        out.put("referenceId", tx.getReferenceId());
        out.put("amountInr", tx.getAmountInr());
        out.put("amountPaise", tx.getAmountPaise());
        out.put("currency", tx.getCurrency());
        out.put("verifiedAt", tx.getVerifiedAt());
        out.put("fulfillmentResult", fulfillmentResult);
        return out;
    }

    // ==================== AUTH & CREDENTIAL HELPERS ====================

    private PayerIdentity requireAuthenticatedPayer(HttpServletRequest request) {
        return requireAuthenticatedPayer(request, null);
    }

    private PayerIdentity requireAuthenticatedPayer(HttpServletRequest request, String moduleType) {
        UserAccount user = sessionAuthService.getCurrentUser(request).orElse(null);
        if (("ORGANIZER_PAYMENT".equalsIgnoreCase(moduleType) || "EVENT_PRO_PAYMENT".equalsIgnoreCase(moduleType))
                && (user == null || (user.getRole() != UserRole.EVENT_MANAGEMENT && user.getRole() != UserRole.ADMIN))) {
            user = sessionAuthService.requireUser(request, UserRole.EVENT_MANAGEMENT);
        }
        if ("FACE_REQUEST_PAYMENT".equalsIgnoreCase(moduleType)
                && (user == null || user.getRole() != UserRole.PRODUCTION_HOUSE)) {
            user = sessionAuthService.requireUser(request, UserRole.PRODUCTION_HOUSE);
        }
        CastingCompany company = null;

        HttpSession session = request.getSession(false);
        List<UserRole> hintRoles = sessionAuthService.resolvePortalHintRoles(request);
        if (session != null && (user == null || user.getRole() == UserRole.CASTING)
                && (hintRoles.isEmpty() || hintRoles.contains(UserRole.CASTING))) {
            Object roleAttr = session.getAttribute(SessionAuthHelper.SESSION_ROLE);
            Object idAttr = session.getAttribute(SessionAuthHelper.SESSION_USER_ID);
            if (SessionAuthHelper.ROLE_COMPANY.equals(roleAttr) && idAttr instanceof Number cidNum) {
                company = castingCompanyRepository.findById(cidNum.longValue()).orElse(null);
            }
        }
        if (company == null && user != null && user.getRole() == UserRole.CASTING && user.getEmail() != null) {
            company = castingCompanyRepository.findByCompanyEmailIgnoreCase(user.getEmail()).orElse(null);
        }

        if (user == null && company == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Please sign in before making a payment.");
        }

        if (user != null) {
            return new PayerIdentity(
                    user,
                    company,
                    user.getRole().name(),
                    nonBlank(user.getFullName(), nonBlank(user.getOrganizationName(), "Entertainment World User")),
                    nonBlank(user.getEmail(), ""),
                    nonBlank(user.getPhone(), "")
            );
        }
        return new PayerIdentity(
                null,
                company,
                "CASTING_COMPANY",
                nonBlank(company.getCompanyName(), nonBlank(company.getRepresentativeName(), "Casting Studio")),
                nonBlank(company.getCompanyEmail(), ""),
                nonBlank(company.getContactNumber(), "")
        );
    }

    private CastingCompany resolveCastingCompany(PayerIdentity payer) {
        if (payer.company() != null) return payer.company();
        if (payer.user() != null && payer.user().getEmail() != null) {
            return castingCompanyRepository.findByCompanyEmailIgnoreCase(payer.user().getEmail()).orElse(null);
        }
        return null;
    }

    private void assertOwnership(PayerIdentity payer, RazorpayPaymentTransaction tx) {
        if (payer.user() != null && payer.user().getRole() == UserRole.ADMIN) {
            return;
        }
        boolean userMatch = payer.user() != null && tx.getPayerUserId() != null
                && Objects.equals(payer.user().getId(), tx.getPayerUserId());
        boolean companyMatch = payer.company() != null && tx.getPayerCompanyId() != null
                && Objects.equals(payer.company().getId(), tx.getPayerCompanyId());
        if (!userMatch && !companyMatch) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission to verify this payment order.");
        }
    }

    private String resolveKeyIdOptional() {
        return firstNonBlank(
                environment.getProperty("RAZORPAY_KEY_ID"),
                environment.getProperty("razorpay.key.id")
        );
    }

    private String resolveKeySecretOptional() {
        return firstNonBlank(
                environment.getProperty("RAZORPAY_KEY_SECRET"),
                environment.getProperty("razorpay.key.secret")
        );
    }

    private String resolveWebhookSecretOptional() {
        return firstNonBlank(
                environment.getProperty("RAZORPAY_WEBHOOK_SECRET"),
                environment.getProperty("razorpay.webhook.secret")
        );
    }

    private String requireKeyId() {
        String k = resolveKeyIdOptional();
        if (k.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay Key ID is not configured (set RAZORPAY_KEY_ID or razorpay.key.id in .env).");
        }
        return k;
    }

    private String requireKeySecret() {
        String s = resolveKeySecretOptional();
        if (s.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Razorpay Key Secret is not configured (set RAZORPAY_KEY_SECRET or razorpay.key.secret in .env).");
        }
        return s;
    }

    private Map<String, String> sanitizeNotes(Map<String, Object> metadata, String moduleType, PayerIdentity payer, String internalTxnRef) {
        Map<String, String> notes = new LinkedHashMap<>();
        notes.put("moduleType", truncate(moduleType, 120));
        notes.put("internalTxnRef", truncate(internalTxnRef, 120));
        notes.put("payerRole", truncate(payer.role(), 120));
        if (metadata != null) {
            for (Map.Entry<String, Object> entry : metadata.entrySet()) {
                if (notes.size() >= 14) break;
                if (entry.getKey() == null || entry.getValue() == null) continue;
                String k = truncate(entry.getKey().trim(), 60);
                String v = truncate(String.valueOf(entry.getValue()).trim(), 240);
                if (!k.isBlank() && !v.isBlank()) {
                    notes.put(k, v);
                }
            }
        }
        return notes;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> asMap(Object obj) {
        if (obj instanceof Map<?, ?> raw) {
            Map<String, Object> copy = new LinkedHashMap<>();
            raw.forEach((k, v) -> {
                if (k != null) copy.put(String.valueOf(k), v);
            });
            return copy;
        }
        return new LinkedHashMap<>();
    }

    private Map<String, Object> parseJsonMap(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            Map<String, Object> parsed = objectMapper.readValue(json, MAP_TYPE);
            return parsed != null ? parsed : new LinkedHashMap<>();
        } catch (Exception ex) {
            return new LinkedHashMap<>();
        }
    }

    private static BigDecimal parseDecimal(Object v) {
        if (v == null) return null;
        try {
            return new BigDecimal(String.valueOf(v).trim());
        } catch (Exception ex) {
            return null;
        }
    }

    private long extractGuestCount(UserAudienceBooking b) {
        if (b == null || b.getNotes() == null) return 1L;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("Guests:\\s*(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE).matcher(b.getNotes());
        if (m.find()) {
            try { return Math.max(1L, Long.parseLong(m.group(1))); } catch (NumberFormatException ignored) {}
        }
        return 1L;
    }

    private static Long parseLong(Object v) {
        if (v == null) return null;
        try {
            String s = String.valueOf(v).trim();
            return s.isBlank() ? null : Long.parseLong(s);
        } catch (Exception ex) {
            return null;
        }
    }

    private static int parseInt(Object v, int fallback) {
        if (v == null) return fallback;
        try {
            String s = String.valueOf(v).trim();
            return s.isBlank() ? fallback : Integer.parseInt(s);
        } catch (Exception ex) {
            return fallback;
        }
    }

    private static String str(Object v) {
        return v == null ? "" : String.valueOf(v);
    }

    private static String nonBlank(String value, String fallback) {
        return value != null && !value.isBlank() ? value : (fallback != null ? fallback : "");
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) return a.trim();
        if (b != null && !b.isBlank()) return b.trim();
        return "";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static String formatPaymentMethodLabel(Object rawMethod, int maxLen) {
        String m = rawMethod == null ? "" : String.valueOf(rawMethod).trim().toUpperCase(Locale.ROOT);
        if (m.isBlank()) return "RAZORPAY";
        return truncate("RAZORPAY_" + m.replaceAll("[^A-Z0-9_]", "_"), maxLen);
    }

    private String keyId() {
        return resolveKeyIdOptional();
    }

    private String resolvePaymentMethodFromGatewayOrMetadata(
            String keySecret,
            String keyId,
            String paymentId,
            Map<String, Object> metadata,
            String existingMethod
    ) {
        try {
            if (gatewayClient != null && keyId != null && !keyId.isBlank()) {
                Optional<RazorpayGatewayClient.RazorpayPaymentInfo> info = gatewayClient.fetchPayment(keyId, keySecret, paymentId);
                if (info != null && info.isPresent() && info.get().method() != null && !info.get().method().isBlank()) {
                    return info.get().method().trim().toUpperCase(Locale.ROOT);
                }
            }
        } catch (Exception ignored) {}
        String fromMeta = str(metadata.get("paymentMethod")).trim();
        if (!fromMeta.isBlank()) return fromMeta.toUpperCase(Locale.ROOT);
        return existingMethod != null ? existingMethod : "RAZORPAY";
    }

    private static long parseLongOrZero(Object v) {
        Long val = parseLong(v);
        return val != null ? val : 0L;
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest((input == null ? "" : input).getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    private record PayerIdentity(
            UserAccount user,
            CastingCompany company,
            String role,
            String name,
            String email,
            String contact
    ) {
    }
}
