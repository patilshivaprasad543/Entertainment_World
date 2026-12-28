package com.talentplatform.brand.bph.service;

import com.example.demo.model.ProductionHouse;
import com.example.demo.repository.ProductionHouseRepository;
import com.talentplatform.brand.bph.model.BphNotification;
import com.talentplatform.brand.bph.model.PromotionAgreement;
import com.talentplatform.brand.bph.repository.BphNotificationRepository;
import com.talentplatform.brand.bph.repository.PromotionAgreementRepository;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.BrandPromotionalVideo;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.BrandPromotionalVideoRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PromotionAgreementService {

    private final PromotionAgreementRepository agreements;
    private final ProductionHouseRepository productionHouses;
    private final BrandProfileRepository brandProfiles;
    private final BrandPromotionalVideoRepository promoVideos;
    private final BphNotificationRepository notifications;

    public PromotionAgreementService(PromotionAgreementRepository agreements,
                                     ProductionHouseRepository productionHouses,
                                     BrandProfileRepository brandProfiles,
                                     BrandPromotionalVideoRepository promoVideos,
                                     BphNotificationRepository notifications) {
        this.agreements = agreements;
        this.productionHouses = productionHouses;
        this.brandProfiles = brandProfiles;
        this.promoVideos = promoVideos;
        this.notifications = notifications;
    }

    // ==================== DIRECTORY (NO DB IDs EXPOSED) ====================

    public List<Map<String, Object>> listProductionHousesDirectory(String q) {
        String query = q == null ? "" : q.trim().toLowerCase(Locale.ROOT);
        List<ProductionHouse> all = productionHouses.findAll();
        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductionHouse ph : all) {
            String companyName = safe(ph.getCompanyName());
            String email = safe(ph.getOfficialEmail());
            if (email.isBlank() && ph.getUserAccount() != null) {
                email = safe(ph.getUserAccount().getEmail());
            }
            if (companyName.isBlank() || email.isBlank()) continue;
            if (!query.isBlank()
                    && !companyName.toLowerCase(Locale.ROOT).contains(query)
                    && !email.toLowerCase(Locale.ROOT).contains(query)
                    && !safe(ph.getCity()).toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("company_name", companyName);
            m.put("email", email);
            m.put("city", safe(ph.getCity()));
            m.put("state", safe(ph.getState()));
            m.put("companyType", safe(ph.getCompanyType()));
            out.add(m);
        }
        out.sort(Comparator.comparing(m -> String.valueOf(m.getOrDefault("company_name", "")).toLowerCase(Locale.ROOT)));
        return out;
    }

    // ==================== LISTING (STRICT COMPANY NAME & EMAIL) ====================

    public List<Map<String, Object>> listForBrand(BrandProfile brand) {
        String brandName = safe(brand.getBrandName());
        String brandEmail = safe(brand.getAccountEmail());
        Set<String> seen = new LinkedHashSet<>();
        List<PromotionAgreement> result = new ArrayList<>();

        if (!brandName.isBlank() && !brandEmail.isBlank()) {
            for (PromotionAgreement a : agreements.findByBrandCompanyNameIgnoreCaseAndBrandEmailIgnoreCaseOrderByUpdatedAtDesc(brandName, brandEmail)) {
                if (seen.add(a.getAgreementCode())) result.add(a);
            }
        }
        if (!brandEmail.isBlank()) {
            for (PromotionAgreement a : agreements.findByBrandEmailIgnoreCaseOrderByUpdatedAtDesc(brandEmail)) {
                if (seen.add(a.getAgreementCode())) result.add(a);
            }
        }
        if (!brandName.isBlank()) {
            for (PromotionAgreement a : agreements.findByBrandCompanyNameIgnoreCaseOrderByUpdatedAtDesc(brandName)) {
                if (seen.add(a.getAgreementCode())) result.add(a);
            }
        }
        result.sort(Comparator.comparing(PromotionAgreement::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return result.stream().map(this::toDto).toList();
    }

    public List<Map<String, Object>> listForProductionHouse(ProductionHouse ph) {
        String phName = safe(ph.getCompanyName());
        String phEmail = resolvePhEmail(ph);
        Set<String> seen = new LinkedHashSet<>();
        List<PromotionAgreement> result = new ArrayList<>();

        if (!phName.isBlank() && !phEmail.isBlank()) {
            for (PromotionAgreement a : agreements.findByProductionCompanyNameIgnoreCaseAndProductionEmailIgnoreCaseOrderByUpdatedAtDesc(phName, phEmail)) {
                if (seen.add(a.getAgreementCode())) result.add(a);
            }
        }
        if (!phEmail.isBlank()) {
            for (PromotionAgreement a : agreements.findByProductionEmailIgnoreCaseOrderByUpdatedAtDesc(phEmail)) {
                if (seen.add(a.getAgreementCode())) result.add(a);
            }
        }
        if (!phName.isBlank()) {
            for (PromotionAgreement a : agreements.findByProductionCompanyNameIgnoreCaseOrderByUpdatedAtDesc(phName)) {
                if (seen.add(a.getAgreementCode())) result.add(a);
            }
        }
        result.sort(Comparator.comparing(PromotionAgreement::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return result.stream().map(this::toDto).toList();
    }

    // ==================== CREATE ====================

    @Transactional
    public Map<String, Object> createAgreement(BrandProfile brand, Map<String, Object> body) {
        if (body == null) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agreement details are required.");

        String phCompanyName = firstNonBlank(str(body.get("production_company_name")), str(body.get("productionCompanyName")));
        String phEmail = firstNonBlank(str(body.get("production_email")), str(body.get("productionEmail")));
        String title = str(body.get("title"));
        String videoBrief = firstNonBlank(str(body.get("videoBrief")), str(body.get("brief")));
        LocalDate shootDate = parseDate(body.get("shootDate"));
        LocalDate deliveryDate = parseDate(body.get("deliveryDate"));
        BigDecimal agreedBudget = parseDecimal(body.get("agreedBudget"));

        if (phCompanyName.isBlank() || phEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Production House company_name and email are required.");
        }
        if (title.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campaign / Promo Video title is required.");
        }
        if (agreedBudget.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agreed budget must be greater than zero.");
        }

        // Resolve brand identity strictly from logged-in BrandProfile
        String brandCompanyName = firstNonBlank(safe(brand.getBrandName()), "Brand Partner");
        String brandEmail = safe(brand.getAccountEmail());
        if (brandEmail.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand account email is missing.");
        }

        PromotionAgreement a = new PromotionAgreement();
        a.setAgreementCode(generateNextAgreementCode());
        a.setModulePrefix("EW-PRM");
        a.setBrandCompanyName(brandCompanyName);
        a.setBrandEmail(brandEmail);
        a.setProductionCompanyName(phCompanyName);
        a.setProductionEmail(phEmail);
        a.setTitle(title);
        a.setVideoBrief(videoBrief);
        a.setShootDate(shootDate);
        a.setDeliveryDate(deliveryDate);
        a.setAgreedBudget(agreedBudget);
        a.setGstRate(new BigDecimal("18.00"));
        a.recalculateGst();
        a.setStatus("Pending Signature");
        a.setPaymentStatus("Unpaid");

        PromotionAgreement saved = agreements.save(a);
        notifyProductionHouseByIdentity(phCompanyName, phEmail,
                "New Promotion Agreement " + saved.getAgreementCode(),
                brandCompanyName + " sent you Promotion Agreement " + saved.getAgreementCode() + " for \"" + title + "\" (Budget: ₹" + agreedBudget.toPlainString() + ").");
        return toDto(saved);
    }

    // ==================== PRODUCTION HOUSE ACTIONS ====================

    @Transactional
    public Map<String, Object> signByProductionHouse(ProductionHouse ph, String agreementCode, String signerName) {
        PromotionAgreement a = requireForProductionHouse(ph, agreementCode);
        if (!a.isProductionSigned()) {
            a.setProductionSigned(true);
            a.setProductionSignedBy(firstNonBlank(signerName, ph.getCompanyName()));
            a.setProductionSignedAt(LocalDateTime.now());
            if (a.isBrandSigned()) {
                if ("Pending Signature".equalsIgnoreCase(a.getStatus()) || "Awaiting Countersign".equalsIgnoreCase(a.getStatus())) {
                    a.setStatus("Signed");
                }
            } else {
                a.setStatus("Production Signed");
            }
            agreements.save(a);
            notifyBrandByIdentity(a.getBrandCompanyName(), a.getBrandEmail(),
                    a.getAgreementCode() + " Signed by Production House",
                    ph.getCompanyName() + " signed Promotion Agreement " + a.getAgreementCode() + " (\"" + a.getTitle() + "\"). Please countersign.");
        }
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> uploadVideoDraft(ProductionHouse ph, String agreementCode, String videoUrl, String versionNotes, boolean isFinal) {
        PromotionAgreement a = requireForProductionHouse(ph, agreementCode);
        String cleanUrl = safe(videoUrl);
        if (cleanUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Promotional video file or URL is required.");
        }
        a.setVideoUrl(cleanUrl);
        a.setVideoVersionNotes(safe(versionNotes));
        a.setVideoIsFinal(isFinal);
        a.setVideoSubmittedAt(LocalDateTime.now());
        a.setDraftRevisionCount((a.getDraftRevisionCount() == null ? 0 : a.getDraftRevisionCount()) + 1);
        a.setStatus("Draft Submitted");
        agreements.save(a);

        notifyBrandByIdentity(a.getBrandCompanyName(), a.getBrandEmail(),
                (isFinal ? "Final Video" : "Draft Video") + " Submitted · " + a.getAgreementCode(),
                ph.getCompanyName() + " uploaded a " + (isFinal ? "final promotional video" : "video draft")
                        + " for " + a.getAgreementCode() + " (\"" + a.getTitle() + "\"). Review it in Promotion → Promotion Agreements.");
        return toDto(a);
    }

    // ==================== BRAND ACTIONS ====================

    @Transactional
    public Map<String, Object> countersignByBrand(BrandProfile brand, String agreementCode, String signerName) {
        PromotionAgreement a = requireForBrand(brand, agreementCode);
        if (!a.isBrandSigned()) {
            a.setBrandSigned(true);
            a.setBrandSignedBy(firstNonBlank(signerName, brand.getBrandName()));
            a.setBrandSignedAt(LocalDateTime.now());
            if (a.isProductionSigned()) {
                if ("Pending Signature".equalsIgnoreCase(a.getStatus())
                        || "Production Signed".equalsIgnoreCase(a.getStatus())
                        || "Awaiting Countersign".equalsIgnoreCase(a.getStatus())) {
                    a.setStatus("Signed");
                }
            } else {
                a.setStatus("Awaiting Countersign");
            }
            agreements.save(a);
            notifyProductionHouseByIdentity(a.getProductionCompanyName(), a.getProductionEmail(),
                    a.getAgreementCode() + " Countersigned by Brand",
                    a.getBrandCompanyName() + " countersigned Promotion Agreement " + a.getAgreementCode() + " (\"" + a.getTitle() + "\"). You can now proceed with shoot & upload drafts.");
        }
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> reviewVideoDraft(BrandProfile brand, String agreementCode, String action, String feedback, boolean addToPromoLibrary) {
        PromotionAgreement a = requireForBrand(brand, agreementCode);
        String act = safe(action).toUpperCase(Locale.ROOT);
        if (a.getVideoUrl() == null || a.getVideoUrl().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No promotional video has been submitted yet.");
        }

        if ("REQUEST_CHANGES".equals(act) || "CHANGES".equals(act) || "REJECT".equals(act)) {
            a.setStatus("Changes Requested");
            a.setBrandFeedbackNotes(safe(feedback));
            agreements.save(a);
            notifyProductionHouseByIdentity(a.getProductionCompanyName(), a.getProductionEmail(),
                    "Changes Requested · " + a.getAgreementCode(),
                    a.getBrandCompanyName() + " requested changes on " + a.getAgreementCode() + ": " + safe(feedback));
            return toDto(a);
        }

        if ("APPROVE".equals(act) || "APPROVE_FINAL".equals(act)) {
            a.setStatus("Approved");
            a.setVideoApprovedAt(LocalDateTime.now());
            if (!safe(feedback).isBlank()) {
                a.setBrandFeedbackNotes(safe(feedback));
            }
            if (addToPromoLibrary && !a.isAddedToPromoLibrary()) {
                BrandPromotionalVideo v = new BrandPromotionalVideo();
                v.setBrandId(brand.getId());
                v.setBrandName(firstNonBlank(brand.getBrandName(), a.getBrandCompanyName()));
                v.setTitle(a.getTitle());
                v.setDescription("Approved via " + a.getAgreementCode() + " · Produced by " + a.getProductionCompanyName()
                        + (a.getVideoBrief() != null && !a.getVideoBrief().isBlank() ? "\n" + a.getVideoBrief() : ""));
                v.setVideoUrl(a.getVideoUrl());
                v.setCategory("Commercial Ad");
                v.setAvailabilityType("NONE");
                v.setCreatedAt(LocalDateTime.now());
                promoVideos.save(v);
                a.setAddedToPromoLibrary(true);
            }
            agreements.save(a);
            notifyProductionHouseByIdentity(a.getProductionCompanyName(), a.getProductionEmail(),
                    "Final Video Approved · " + a.getAgreementCode(),
                    a.getBrandCompanyName() + " approved the final promotional video for " + a.getAgreementCode() + ". Settlement is now unlocked.");
            return toDto(a);
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported review action: " + action);
    }

    @Transactional
    public Map<String, Object> recordAdvancePayment(BrandProfile brand, String agreementCode, BigDecimal amount, String paymentRef) {
        PromotionAgreement a = requireForBrand(brand, agreementCode);
        BigDecimal adv = (amount != null && amount.compareTo(BigDecimal.ZERO) > 0)
                ? amount
                : a.getAgreedBudget().multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
        a.setAdvancePaid(true);
        a.setAdvanceAmount(adv);
        a.setAdvancePaidAt(LocalDateTime.now());
        a.setAdvancePaymentRef(firstNonBlank(paymentRef, "ADV-" + a.getAgreementCode()));
        if (!"Settled via Razorpay".equalsIgnoreCase(a.getPaymentStatus()) && !"Mutual Cash Paid".equalsIgnoreCase(a.getPaymentStatus())) {
            a.setPaymentStatus("Advance Paid");
        }
        agreements.save(a);
        notifyProductionHouseByIdentity(a.getProductionCompanyName(), a.getProductionEmail(),
                "Advance Paid · " + a.getAgreementCode(),
                a.getBrandCompanyName() + " recorded an advance payment of ₹" + adv.toPlainString() + " for " + a.getAgreementCode() + ".");
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> settleAgreement(BrandProfile brand, String agreementCode, String mode, String paymentRef) {
        PromotionAgreement a = requireForBrand(brand, agreementCode);
        String m = safe(mode).toUpperCase(Locale.ROOT);
        a.recalculateGst();
        String year = String.valueOf(LocalDate.now().getYear());
        String suffix = a.getAgreementCode().replace("EW-PRM-", "");
        if ("RAZORPAY".equals(m)) {
            a.setSettlementMode("RAZORPAY");
            a.setPaymentStatus("Settled via Razorpay");
            a.setSettlementRef(firstNonBlank(paymentRef, "RZP-PRM-" + suffix + "-" + (System.currentTimeMillis() % 10000)));
            a.setInvoiceNumber("GST-PRM-" + year + "-" + suffix);
        } else if ("MUTUAL_CASH".equals(m) || "CASH".equals(m)) {
            a.setSettlementMode("MUTUAL_CASH");
            a.setPaymentStatus("Mutual Cash Paid");
            a.setSettlementRef(firstNonBlank(paymentRef, "CASH-PRM-" + suffix));
            a.setInvoiceNumber("REC-PRM-" + year + "-" + suffix);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid settlement mode. Use RAZORPAY or MUTUAL_CASH.");
        }
        a.setSettledAt(LocalDateTime.now());
        a.setStatus("Completed");
        a.setCompletedAt(LocalDateTime.now());
        agreements.save(a);

        notifyProductionHouseByIdentity(a.getProductionCompanyName(), a.getProductionEmail(),
                a.getPaymentStatus() + " · " + a.getAgreementCode(),
                a.getBrandCompanyName() + " settled " + a.getAgreementCode() + " (" + a.getPaymentStatus() + ", Total incl. GST: ₹" + a.getTotalAmountWithGst().toPlainString() + ").");
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> rateProductionHouse(BrandProfile brand, String agreementCode, int rating, String feedback) {
        PromotionAgreement a = requireForBrand(brand, agreementCode);
        if (!"Completed".equalsIgnoreCase(a.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating is unlocked only after the agreement is settled and Completed.");
        }
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5 stars.");
        }
        a.setRating(rating);
        a.setRatingFeedback(safe(feedback));
        a.setRatedAt(LocalDateTime.now());
        agreements.save(a);

        notifyProductionHouseByIdentity(a.getProductionCompanyName(), a.getProductionEmail(),
                "New " + rating + "★ Rating · " + a.getAgreementCode(),
                a.getBrandCompanyName() + " rated you " + rating + "/5 for " + a.getAgreementCode()
                        + (safe(feedback).isBlank() ? "." : ": \"" + safe(feedback) + "\""));
        return toDto(a);
    }

    // ==================== AI SUPPORT BOT CONTEXT ====================

    public String summarizeForBrandAi(BrandProfile brand) {
        if (brand == null) return "No EW-PRM promotion agreements yet.";
        List<Map<String, Object>> list = listForBrand(brand);
        if (list.isEmpty()) {
            return "No EW-PRM promotion agreements with Production Houses yet.";
        }
        return list.stream().limit(12).map(m -> String.format(
                "%s (%s · Production House: %s · Status: %s · Signed: PH=%s, Brand=%s · VideoDraft: %s · Payment: %s · Budget: ₹%s incl. GST ₹%s%s)",
                m.get("agreementCode"),
                m.get("title"),
                m.get("production_company_name"),
                m.get("status"),
                Boolean.TRUE.equals(m.get("production_signed")) ? "Yes" : "No",
                Boolean.TRUE.equals(m.get("brand_signed")) ? "Yes" : "No",
                (m.get("videoUrl") != null && !String.valueOf(m.get("videoUrl")).isBlank()) ? "Uploaded" : "Pending",
                m.get("paymentStatus"),
                m.get("agreedBudget"),
                m.get("totalAmountWithGst"),
                m.get("rating") != null ? " · Rating: " + m.get("rating") + "/5" : ""
        )).collect(Collectors.joining("; "));
    }

    // ==================== DTO (STRICTLY NO DB ID) ====================

    public Map<String, Object> toDto(PromotionAgreement a) {
        Map<String, Object> m = new LinkedHashMap<>();
        // Deliberately NO "id" field exposed
        m.put("agreementCode", a.getAgreementCode());
        m.put("modulePrefix", "EW-PRM");
        m.put("brand_company_name", a.getBrandCompanyName());
        m.put("brand_email", a.getBrandEmail());
        m.put("production_company_name", a.getProductionCompanyName());
        m.put("production_email", a.getProductionEmail());
        m.put("title", a.getTitle());
        m.put("videoBrief", safe(a.getVideoBrief()));
        m.put("shootDate", a.getShootDate() != null ? a.getShootDate().toString() : "");
        m.put("deliveryDate", a.getDeliveryDate() != null ? a.getDeliveryDate().toString() : "");
        m.put("agreedBudget", a.getAgreedBudget());
        m.put("gstRate", a.getGstRate());
        m.put("gstAmount", a.getGstAmount());
        m.put("totalAmountWithGst", a.getTotalAmountWithGst());
        m.put("status", a.getStatus());
        m.put("production_signed", a.isProductionSigned());
        m.put("productionSignedBy", safe(a.getProductionSignedBy()));
        m.put("productionSignedAt", a.getProductionSignedAt() != null ? a.getProductionSignedAt().toString() : "");
        m.put("brand_signed", a.isBrandSigned());
        m.put("brandSignedBy", safe(a.getBrandSignedBy()));
        m.put("brandSignedAt", a.getBrandSignedAt() != null ? a.getBrandSignedAt().toString() : "");
        m.put("videoUrl", safe(a.getVideoUrl()));
        m.put("videoVersionNotes", safe(a.getVideoVersionNotes()));
        m.put("videoIsFinal", a.isVideoIsFinal());
        m.put("videoSubmittedAt", a.getVideoSubmittedAt() != null ? a.getVideoSubmittedAt().toString() : "");
        m.put("draftRevisionCount", a.getDraftRevisionCount() == null ? 0 : a.getDraftRevisionCount());
        m.put("brandFeedbackNotes", safe(a.getBrandFeedbackNotes()));
        m.put("videoApprovedAt", a.getVideoApprovedAt() != null ? a.getVideoApprovedAt().toString() : "");
        m.put("addedToPromoLibrary", a.isAddedToPromoLibrary());
        m.put("advancePaid", a.isAdvancePaid());
        m.put("advanceAmount", a.getAdvanceAmount() != null ? a.getAdvanceAmount() : BigDecimal.ZERO);
        m.put("advancePaymentRef", safe(a.getAdvancePaymentRef()));
        m.put("advancePaidAt", a.getAdvancePaidAt() != null ? a.getAdvancePaidAt().toString() : "");
        m.put("paymentStatus", a.getPaymentStatus());
        m.put("settlementMode", safe(a.getSettlementMode()));
        m.put("settlementRef", safe(a.getSettlementRef()));
        m.put("settledAt", a.getSettledAt() != null ? a.getSettledAt().toString() : "");
        m.put("invoiceNumber", safe(a.getInvoiceNumber()));
        m.put("completedAt", a.getCompletedAt() != null ? a.getCompletedAt().toString() : "");
        m.put("rating", a.getRating());
        m.put("ratingFeedback", safe(a.getRatingFeedback()));
        m.put("ratedAt", a.getRatedAt() != null ? a.getRatedAt().toString() : "");
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : "");
        m.put("updatedAt", a.getUpdatedAt() != null ? a.getUpdatedAt().toString() : "");
        return m;
    }

    // ==================== HELPERS ====================

    private synchronized String generateNextAgreementCode() {
        int maxNum = 1000;
        for (PromotionAgreement existing : agreements.findAll()) {
            String code = safe(existing.getAgreementCode()).toUpperCase(Locale.ROOT);
            if (code.startsWith("EW-PRM-")) {
                try {
                    int n = Integer.parseInt(code.substring(7).trim());
                    if (n > maxNum) maxNum = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        return "EW-PRM-" + (maxNum + 1);
    }

    private PromotionAgreement requireForBrand(BrandProfile brand, String agreementCode) {
        PromotionAgreement a = agreements.findByAgreementCodeIgnoreCase(safe(agreementCode))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion Agreement not found: " + agreementCode));
        boolean emailMatch = !safe(brand.getAccountEmail()).isBlank() && safe(brand.getAccountEmail()).equalsIgnoreCase(safe(a.getBrandEmail()));
        boolean nameMatch = !safe(brand.getBrandName()).isBlank() && safe(brand.getBrandName()).equalsIgnoreCase(safe(a.getBrandCompanyName()));
        if (!emailMatch && !nameMatch) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This agreement does not belong to your Brand workspace.");
        }
        return a;
    }

    private PromotionAgreement requireForProductionHouse(ProductionHouse ph, String agreementCode) {
        PromotionAgreement a = agreements.findByAgreementCodeIgnoreCase(safe(agreementCode))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion Agreement not found: " + agreementCode));
        String phEmail = resolvePhEmail(ph);
        boolean emailMatch = !phEmail.isBlank() && phEmail.equalsIgnoreCase(safe(a.getProductionEmail()));
        boolean nameMatch = !safe(ph.getCompanyName()).isBlank() && safe(ph.getCompanyName()).equalsIgnoreCase(safe(a.getProductionCompanyName()));
        if (!emailMatch && !nameMatch) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This agreement does not belong to your Production House workspace.");
        }
        return a;
    }

    private void notifyBrandByIdentity(String brandCompanyName, String brandEmail, String title, String body) {
        try {
            brandProfiles.findAll().stream()
                    .filter(b -> (!safe(brandEmail).isBlank() && safe(brandEmail).equalsIgnoreCase(safe(b.getAccountEmail())))
                            || (!safe(brandCompanyName).isBlank() && safe(brandCompanyName).equalsIgnoreCase(safe(b.getBrandName()))))
                    .findFirst()
                    .ifPresent(b -> {
                        BphNotification n = new BphNotification();
                        n.setRecipientRole("BRAND");
                        n.setRecipientId(b.getId());
                        n.setTitle(title);
                        n.setBody(body);
                        notifications.save(n);
                    });
        } catch (Exception ignored) {}
    }

    private void notifyProductionHouseByIdentity(String phCompanyName, String phEmail, String title, String body) {
        try {
            productionHouses.findAll().stream()
                    .filter(p -> (!safe(phEmail).isBlank() && safe(phEmail).equalsIgnoreCase(resolvePhEmail(p)))
                            || (!safe(phCompanyName).isBlank() && safe(phCompanyName).equalsIgnoreCase(safe(p.getCompanyName()))))
                    .findFirst()
                    .ifPresent(p -> {
                        BphNotification n = new BphNotification();
                        n.setRecipientRole("PRODUCTION_HOUSE");
                        n.setRecipientId(p.getId());
                        n.setTitle(title);
                        n.setBody(body);
                        notifications.save(n);
                    });
        } catch (Exception ignored) {}
    }

    private String resolvePhEmail(ProductionHouse ph) {
        if (ph == null) return "";
        if (!safe(ph.getOfficialEmail()).isBlank()) return safe(ph.getOfficialEmail());
        if (ph.getUserAccount() != null && !safe(ph.getUserAccount().getEmail()).isBlank()) {
            return safe(ph.getUserAccount().getEmail());
        }
        return "";
    }

    private static String safe(String v) { return v == null ? "" : v.trim(); }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
    private static LocalDate parseDate(Object o) {
        String s = str(o);
        if (s.isBlank()) return null;
        try { return LocalDate.parse(s.length() >= 10 ? s.substring(0, 10) : s); } catch (Exception ignored) { return null; }
    }
    private static BigDecimal parseDecimal(Object o) {
        String s = str(o).replace(",", "");
        if (s.isBlank()) return BigDecimal.ZERO;
        try { return new BigDecimal(s); } catch (Exception ignored) { return BigDecimal.ZERO; }
    }
}
