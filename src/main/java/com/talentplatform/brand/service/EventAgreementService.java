package com.talentplatform.brand.service;

import com.example.demo.model.OrganizerProfile;
import com.example.demo.model.UserAccount;
import com.example.demo.model.VendorNotification;
import com.example.demo.repository.OrganizerProfileRepository;
import com.example.demo.repository.UserAccountRepository;
import com.example.demo.repository.VendorNotificationRepository;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import org.springframework.beans.factory.annotation.Qualifier;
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
public class EventAgreementService {

    private final EventAgreementRepository agreements;
    private final BrandProfileRepository brandProfiles;
    private final OrganizerProfileRepository organizerProfiles;
    private final UserAccountRepository userAccounts;
    private final PaymentInvoiceRepository invoices;
    private final NotificationRepository brandNotifications;
    private final VendorNotificationRepository vendorNotifications;

    public EventAgreementService(EventAgreementRepository agreements,
                                 BrandProfileRepository brandProfiles,
                                 OrganizerProfileRepository organizerProfiles,
                                 UserAccountRepository userAccounts,
                                 PaymentInvoiceRepository invoices,
                                 @Qualifier("brandNotificationRepository") NotificationRepository brandNotifications,
                                 VendorNotificationRepository vendorNotifications) {
        this.agreements = agreements;
        this.brandProfiles = brandProfiles;
        this.organizerProfiles = organizerProfiles;
        this.userAccounts = userAccounts;
        this.invoices = invoices;
        this.brandNotifications = brandNotifications;
        this.vendorNotifications = vendorNotifications;
    }

    // ==================== AUTO-CREATION (IDEMPOTENT) ====================

    @Transactional
    public EventAgreement autoCreateFromEnquiry(EventVenueEnquiry enquiry) {
        if (enquiry == null || safe(enquiry.getEnquiryCode()).isBlank()) return null;
        Optional<EventAgreement> existing = agreements.findBySourceReferenceCodeIgnoreCase(enquiry.getEnquiryCode());
        if (existing.isPresent()) return existing.get();

        EventAgreement a = new EventAgreement();
        a.setAgreementCode(generateNextCode());
        a.setModulePrefix("EW-EVT");
        a.setSourceType("VENUE_ENQUIRY");
        a.setSourceReferenceCode(enquiry.getEnquiryCode());
        a.setBrandCompanyName(firstNonBlank(enquiry.getBrandName(), "Brand Partner"));
        a.setBrandEmail(safe(enquiry.getBrandEmail()));
        a.setEventCompanyName(firstNonBlank(enquiry.getEventCompanyName(), "Event Company"));
        a.setEventCompanyEmail(safe(enquiry.getEventCompanyEmail()));
        a.setEventTitle(firstNonBlank(enquiry.getSelectedVenueName(), enquiry.getEventTypes(), enquiry.getServiceType(), "Event Booking"));
        a.setServiceOrTierType(normalizeServiceType(enquiry.getServiceType()));
        a.setCity(firstNonBlank(enquiry.getEventCompanyCity(), enquiry.getPlaceLocality(), ""));
        a.setStartDate(enquiry.getStartDate());
        a.setEndDate(enquiry.getEndDate() != null ? enquiry.getEndDate() : enquiry.getStartDate());
        a.setDeliverables(firstNonBlank(enquiry.getQuoteNotes(), enquiry.getEventTypes(), "Venue booking & event execution as quoted."));
        a.setAttachedPromoVideosJson(enquiry.getAttachedPromoVideosJson());
        BigDecimal amt = enquiry.getQuoteAmount() != null && enquiry.getQuoteAmount().compareTo(BigDecimal.ZERO) > 0
                ? enquiry.getQuoteAmount()
                : (enquiry.getBudgetAmount() != null ? enquiry.getBudgetAmount() : BigDecimal.ZERO);
        a.setAgreedAmount(amt);
        a.setGstType("CGST_SGST");
        a.setGstRate(new BigDecimal("18.00"));
        a.recalculateTotals();
        a.setStatus("Pending Signature");
        a.setPaymentStatus("Unpaid");

        // Resolve brand logo if available
        resolveBrandProfile(a.getBrandCompanyName(), a.getBrandEmail())
                .ifPresent(bp -> a.setBrandLogoUrl(safe(bp.getLogoUrl())));

        EventAgreement saved = agreements.save(a);
        notifyEventCompany(saved.getEventCompanyEmail(), "New Event Agreement " + saved.getAgreementCode(),
                saved.getBrandCompanyName() + " accepted your quote and generated Event Agreement " + saved.getAgreementCode() + " for " + saved.getEventTitle() + ".");
        notifyBrand(saved.getBrandCompanyName(), saved.getBrandEmail(),
                "Event Agreement " + saved.getAgreementCode() + " Generated",
                "Event Agreement " + saved.getAgreementCode() + " with " + saved.getEventCompanyName() + " is ready for review & countersignature.");
        return saved;
    }

    @Transactional
    public EventAgreement autoCreateFromSponsorship(EventSponsorshipApplication app) {
        if (app == null || safe(app.getReferenceCode()).isBlank()) return null;
        Optional<EventAgreement> existing = agreements.findBySourceReferenceCodeIgnoreCase(app.getReferenceCode());
        if (existing.isPresent()) return existing.get();

        EventAgreement a = new EventAgreement();
        a.setAgreementCode(generateNextCode());
        a.setModulePrefix("EW-EVT");
        a.setSourceType("EVENT_SPONSORSHIP");
        a.setSourceReferenceCode(app.getReferenceCode());
        a.setBrandCompanyName(firstNonBlank(app.getBrandCompanyName(), "Brand Partner"));
        a.setBrandEmail(safe(app.getBrandEmail()));
        a.setEventCompanyName(firstNonBlank(app.getEventCompanyName(), "Event Company"));
        a.setEventCompanyEmail(safe(app.getEventCompanyEmail()));
        a.setEventTitle(firstNonBlank(app.getEventTitle(), "Event Sponsorship"));
        a.setServiceOrTierType(firstNonBlank(app.getSelectedTier(), "Title Sponsor"));
        a.setCity(safe(app.getEventCity()));
        a.setStartDate(app.getEventStartDate());
        a.setEndDate(app.getEventEndDate() != null ? app.getEventEndDate() : app.getEventStartDate());
        a.setDeliverables(firstNonBlank(app.getTierDeliverables(), app.getCustomDeliverableNotes(), "Sponsorship deliverables as approved."));
        a.setBrandLogoUrl(safe(app.getBrandLogoUrl()));
        a.setAttachedPromoVideosJson(app.getAttachedPromoVideosJson());
        BigDecimal amt = app.getTierRateInr() != null ? app.getTierRateInr() : BigDecimal.ZERO;
        a.setAgreedAmount(amt);
        a.setGstType("CGST_SGST");
        a.setGstRate(new BigDecimal("18.00"));
        a.recalculateTotals();
        a.setStatus("Pending Signature");
        a.setPaymentStatus("BARTER".equalsIgnoreCase(app.getTierRateType()) || isBarterTier(a.getServiceOrTierType()) ? "Product Barter Pending" : "Unpaid");

        EventAgreement saved = agreements.save(a);
        notifyBrand(saved.getBrandCompanyName(), saved.getBrandEmail(),
                "Event Sponsorship Agreement " + saved.getAgreementCode() + " Generated",
                saved.getEventCompanyName() + " approved your " + saved.getServiceOrTierType() + " application and generated " + saved.getAgreementCode() + ".");
        notifyEventCompany(saved.getEventCompanyEmail(), "Event Agreement " + saved.getAgreementCode() + " Generated",
                "Event Agreement " + saved.getAgreementCode() + " for " + saved.getBrandCompanyName() + " (" + saved.getServiceOrTierType() + ") is ready for signature.");
        return saved;
    }

    // ==================== LISTING (STRICT COMPANY NAME & EMAIL) ====================

    public List<Map<String, Object>> listForBrand(BrandProfile brand) {
        String brandName = safe(brand.getBrandName());
        String brandEmail = safe(brand.getAccountEmail());
        Set<String> seen = new LinkedHashSet<>();
        List<EventAgreement> list = new ArrayList<>();
        if (!brandEmail.isBlank()) {
            for (EventAgreement a : agreements.findByBrandEmailIgnoreCaseOrderByUpdatedAtDesc(brandEmail)) {
                if (seen.add(a.getAgreementCode())) list.add(a);
            }
        }
        if (!brandName.isBlank()) {
            for (EventAgreement a : agreements.findByBrandCompanyNameIgnoreCaseOrderByUpdatedAtDesc(brandName)) {
                if (seen.add(a.getAgreementCode())) list.add(a);
            }
        }
        list.sort(Comparator.comparing(EventAgreement::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return list.stream().map(this::toDto).toList();
    }

    public List<Map<String, Object>> listForOrganizer(UserAccount orgUser) {
        String orgEmail = safe(orgUser.getEmail());
        String orgName = resolveOrganizerCompanyName(orgUser);
        Set<String> seen = new LinkedHashSet<>();
        List<EventAgreement> list = new ArrayList<>();
        if (!orgEmail.isBlank()) {
            for (EventAgreement a : agreements.findByEventCompanyEmailIgnoreCaseOrderByUpdatedAtDesc(orgEmail)) {
                if (seen.add(a.getAgreementCode())) list.add(a);
            }
        }
        if (!orgName.isBlank()) {
            for (EventAgreement a : agreements.findByEventCompanyNameIgnoreCaseOrderByUpdatedAtDesc(orgName)) {
                if (seen.add(a.getAgreementCode())) list.add(a);
            }
        }
        list.sort(Comparator.comparing(EventAgreement::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return list.stream().map(this::toDto).toList();
    }

    // ==================== EVENT COMPANY ACTIONS ====================

    @Transactional
    public Map<String, Object> signByEventCompany(UserAccount orgUser, String agreementCode, String signerName) {
        EventAgreement a = requireForOrganizer(orgUser, agreementCode);
        String companyName = resolveOrganizerCompanyName(orgUser);
        if (!a.isEventCompanySigned()) {
            a.setEventCompanySigned(true);
            a.setEventCompanySignedBy(firstNonBlank(signerName, companyName, orgUser.getFullName()));
            a.setEventCompanySignedAt(LocalDateTime.now());
            if (a.isBrandSigned() && isSignatureStage(a.getStatus())) {
                a.setStatus("Signed");
            } else if (!a.isBrandSigned()) {
                a.setStatus("Awaiting Brand Countersign");
            }
            agreements.save(a);
            notifyBrand(a.getBrandCompanyName(), a.getBrandEmail(),
                    a.getAgreementCode() + " Signed by Event Company",
                    a.getEventCompanyName() + " signed Event Agreement " + a.getAgreementCode() + " (" + a.getEventTitle() + "). Please countersign.");
        }
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> uploadExecutionProof(UserAccount orgUser, String agreementCode, String mediaUrl, String notes) {
        EventAgreement a = requireForOrganizer(orgUser, agreementCode);
        String cleanUrl = safe(mediaUrl);
        if (cleanUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Execution proof photo or video URL is required.");
        }
        a.setProofMediaUrl(cleanUrl);
        a.setProofNotes(safe(notes));
        a.setProofUploadedAt(LocalDateTime.now());
        a.setProofApproved(false);
        a.setStatus("Proof Uploaded");
        agreements.save(a);
        notifyBrand(a.getBrandCompanyName(), a.getBrandEmail(),
                "Execution Proof Uploaded · " + a.getAgreementCode(),
                a.getEventCompanyName() + " uploaded event-day execution proof for " + a.getAgreementCode() + " (" + a.getEventTitle() + "). Review proof to release balance payment.");
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> confirmOfflinePaymentReceived(UserAccount orgUser, String agreementCode) {
        EventAgreement a = requireForOrganizer(orgUser, agreementCode);
        a.recalculateTotals();
        a.setOfflineConfirmedByEventCompany(true);
        a.setAmountPaid(a.getTotalAmountWithGst());
        a.recalculateTotals();
        if (isBarterTier(a.getServiceOrTierType())) {
            a.setPaymentStatus("Product Barter Confirmed");
        } else if ("DIRECT_UPI".equalsIgnoreCase(a.getPaymentMode())) {
            a.setPaymentStatus("Direct UPI");
        } else if ("NEFT_RTGS".equalsIgnoreCase(a.getPaymentMode())) {
            a.setPaymentStatus("NEFT/RTGS");
        } else {
            a.setPaymentStatus("Mutual Cash Paid");
        }
        a.setInvoiceNumber(firstNonBlank(a.getInvoiceNumber(), generateInvoiceNumber(a)));
        a.setStatus("Completed");
        a.setCompletedAt(LocalDateTime.now());
        agreements.save(a);

        writeBillingInvoice(a, a.getTotalAmountWithGst(), "PAID");
        notifyBrand(a.getBrandCompanyName(), a.getBrandEmail(),
                "Payment Confirmed & Completed · " + a.getAgreementCode(),
                a.getEventCompanyName() + " confirmed receipt of payment for " + a.getAgreementCode() + ". Status is now Completed.");
        return toDto(a);
    }

    // ==================== BRAND ACTIONS ====================

    @Transactional
    public Map<String, Object> countersignByBrand(BrandProfile brand, String agreementCode, String signerName) {
        EventAgreement a = requireForBrand(brand, agreementCode);
        if (!a.isBrandSigned()) {
            a.setBrandSigned(true);
            a.setBrandSignedBy(firstNonBlank(signerName, brand.getBrandName()));
            a.setBrandSignedAt(LocalDateTime.now());
            if (a.isEventCompanySigned() && isSignatureStage(a.getStatus())) {
                a.setStatus("Signed");
            } else if (!a.isEventCompanySigned()) {
                a.setStatus("Event Company Signed".equalsIgnoreCase(a.getStatus()) ? "Signed" : "Pending Signature");
            }
            agreements.save(a);
            notifyEventCompany(a.getEventCompanyEmail(), a.getAgreementCode() + " Countersigned by Brand",
                    a.getBrandCompanyName() + " countersigned Event Agreement " + a.getAgreementCode() + " (" + a.getEventTitle() + ").");
        }
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> reviewExecutionProof(BrandProfile brand, String agreementCode, String action, String feedback) {
        EventAgreement a = requireForBrand(brand, agreementCode);
        if (safe(a.getProofMediaUrl()).isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No execution proof has been uploaded yet.");
        }
        String act = safe(action).toUpperCase(Locale.ROOT);
        if ("APPROVE".equals(act)) {
            a.setProofApproved(true);
            a.setProofApprovedAt(LocalDateTime.now());
            if (!safe(feedback).isBlank()) a.setProofFeedbackNotes(safe(feedback));
            if (isFullyPaid(a)) {
                a.setStatus("Completed");
                a.setCompletedAt(LocalDateTime.now());
            } else {
                a.setStatus("Proof Approved");
            }
            agreements.save(a);
            notifyEventCompany(a.getEventCompanyEmail(), "Execution Proof Approved · " + a.getAgreementCode(),
                    a.getBrandCompanyName() + " approved execution proof for " + a.getAgreementCode() + ".");
            return toDto(a);
        } else if ("REQUEST_CHANGES".equals(act) || "CHANGES".equals(act)) {
            a.setProofApproved(false);
            a.setProofFeedbackNotes(safe(feedback));
            a.setStatus("Changes Requested");
            agreements.save(a);
            notifyEventCompany(a.getEventCompanyEmail(), "Proof Changes Requested · " + a.getAgreementCode(),
                    a.getBrandCompanyName() + " requested updated proof for " + a.getAgreementCode() + ": " + safe(feedback));
            return toDto(a);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported proof review action: " + action);
    }

    @Transactional
    public Map<String, Object> payWithRazorpay(BrandProfile brand, String agreementCode, String plan, String gstType, String paymentRef) {
        EventAgreement a = requireForBrand(brand, agreementCode);
        a.setGstType("IGST".equalsIgnoreCase(gstType) ? "IGST" : "CGST_SGST");
        a.recalculateTotals();
        BigDecimal total = a.getTotalAmountWithGst();
        boolean isAdvance = "ADVANCE_50".equalsIgnoreCase(plan) || "ADVANCE".equalsIgnoreCase(plan);

        BigDecimal payNow;
        if (isAdvance) {
            payNow = total.multiply(new BigDecimal("0.50")).setScale(2, RoundingMode.HALF_UP);
            a.setAmountPaid((a.getAmountPaid() != null ? a.getAmountPaid() : BigDecimal.ZERO).add(payNow));
            if (a.getAmountPaid().compareTo(total) >= 0) {
                a.setAmountPaid(total);
                a.setPaymentStatus("Paid via Razorpay");
            } else {
                a.setAdvancePaid(true);
                a.setPaymentStatus("Advance Paid (50%)");
            }
        } else {
            payNow = a.getRemainingBalance().compareTo(BigDecimal.ZERO) > 0 ? a.getRemainingBalance() : total;
            a.setAmountPaid(total);
            a.setPaymentStatus("Paid via Razorpay");
        }
        a.recalculateTotals();
        a.setPaymentMode("RAZORPAY");
        a.setPaymentRef(firstNonBlank(paymentRef, "RZP-EVT-" + a.getAgreementCode().replace("EW-EVT-", "") + "-" + (System.currentTimeMillis() % 10000)));
        a.setPaidAt(LocalDateTime.now());
        a.setInvoiceNumber(firstNonBlank(a.getInvoiceNumber(), generateInvoiceNumber(a)));

        if (isFullyPaid(a) && a.isProofApproved()) {
            a.setStatus("Completed");
            a.setCompletedAt(LocalDateTime.now());
        } else if (isFullyPaid(a) && !"Proof Uploaded".equalsIgnoreCase(a.getStatus())) {
            a.setStatus("Completed");
            a.setCompletedAt(LocalDateTime.now());
        }

        agreements.save(a);
        writeBillingInvoice(a, payNow, "PAID");
        notifyEventCompany(a.getEventCompanyEmail(), a.getPaymentStatus() + " · " + a.getAgreementCode(),
                a.getBrandCompanyName() + " paid ₹" + payNow.toPlainString() + " via Razorpay for " + a.getAgreementCode() + " (Invoice: " + a.getInvoiceNumber() + ").");
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> recordOfflinePayment(BrandProfile brand, String agreementCode, String mode, String paymentRef) {
        EventAgreement a = requireForBrand(brand, agreementCode);
        String m = safe(mode).toUpperCase(Locale.ROOT);
        if ("BARTER".equals(m) || isBarterTier(a.getServiceOrTierType())) {
            a.setPaymentMode("BARTER");
            a.setPaymentStatus("Product Barter Confirmed");
            a.setPaymentRef(firstNonBlank(paymentRef, "BARTER-" + a.getAgreementCode()));
            a.setPaidAt(LocalDateTime.now());
            a.setOfflineConfirmedByEventCompany(true);
            a.setAmountPaid(a.getTotalAmountWithGst());
            a.recalculateTotals();
            a.setStatus("Completed");
            a.setCompletedAt(LocalDateTime.now());
            agreements.save(a);
            notifyEventCompany(a.getEventCompanyEmail(), "Product Barter Delivery Confirmed · " + a.getAgreementCode(),
                    a.getBrandCompanyName() + " confirmed Product Barter delivery for " + a.getAgreementCode() + ".");
            return toDto(a);
        }

        if (!Set.of("MUTUAL_CASH", "DIRECT_UPI", "NEFT_RTGS").contains(m)) {
            m = "MUTUAL_CASH";
        }
        a.setPaymentMode(m);
        a.setPaymentRef(firstNonBlank(paymentRef, m + "-" + a.getAgreementCode()));
        a.setPaidAt(LocalDateTime.now());
        a.setPaymentStatus("Offline Pending Confirmation");
        a.setStatus("Offline Payment Pending Confirmation");
        a.setInvoiceNumber(firstNonBlank(a.getInvoiceNumber(), generateInvoiceNumber(a)));
        agreements.save(a);

        notifyEventCompany(a.getEventCompanyEmail(), "Confirm Offline Payment · " + a.getAgreementCode(),
                a.getBrandCompanyName() + " logged offline payment (" + m + ", Ref: " + a.getPaymentRef() + ") for " + a.getAgreementCode() + ". Please click \"Confirm Payment Received\" in Event Agreements.");
        return toDto(a);
    }

    @Transactional
    public Map<String, Object> rateEventCompany(BrandProfile brand, String agreementCode, int rating, String feedback) {
        EventAgreement a = requireForBrand(brand, agreementCode);
        if (!"Completed".equalsIgnoreCase(a.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating unlocks only after the agreement is Completed.");
        }
        if (rating < 1 || rating > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5 stars.");
        }
        a.setRating(rating);
        a.setRatingFeedback(safe(feedback));
        a.setRatedAt(LocalDateTime.now());
        agreements.save(a);
        notifyEventCompany(a.getEventCompanyEmail(), "New " + rating + "★ Rating · " + a.getAgreementCode(),
                a.getBrandCompanyName() + " rated your event execution " + rating + "/5 for " + a.getAgreementCode() + ".");
        return toDto(a);
    }

    // ==================== AI SUPPORT BOT CONTEXT ====================

    public String summarizeForBrandAi(BrandProfile brand) {
        if (brand == null) return "No EW-EVT event agreements yet.";
        List<Map<String, Object>> list = listForBrand(brand);
        if (list.isEmpty()) return "No EW-EVT event & sponsorship agreements yet.";
        return list.stream().limit(12).map(m -> String.format(
                "%s (%s · %s · Event Co: %s · Status: %s · Signed: Brand=%s, EventCo=%s · Proof: %s · Payment: %s · Total incl. GST: ₹%s%s)",
                m.get("agreementCode"),
                m.get("eventTitle"),
                m.get("serviceOrTierType"),
                m.get("event_company_name"),
                m.get("status"),
                Boolean.TRUE.equals(m.get("brand_signed")) ? "Yes" : "No",
                Boolean.TRUE.equals(m.get("event_company_signed")) ? "Yes" : "No",
                Boolean.TRUE.equals(m.get("proofApproved")) ? "Approved" : (safe(String.valueOf(m.get("proofMediaUrl"))).isBlank() ? "Pending" : "Uploaded"),
                m.get("paymentStatus"),
                m.get("totalAmountWithGst"),
                m.get("rating") != null ? " · Rating: " + m.get("rating") + "/5" : ""
        )).collect(Collectors.joining("; "));
    }

    // ==================== DTO (STRICTLY NO DB ID) ====================

    public Map<String, Object> toDto(EventAgreement a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("agreementCode", a.getAgreementCode());
        m.put("modulePrefix", "EW-EVT");
        m.put("sourceType", a.getSourceType());
        m.put("sourceReferenceCode", safe(a.getSourceReferenceCode()));
        m.put("brand_company_name", a.getBrandCompanyName());
        m.put("brand_email", a.getBrandEmail());
        m.put("event_company_name", a.getEventCompanyName());
        m.put("event_company_email", a.getEventCompanyEmail());
        m.put("eventTitle", a.getEventTitle());
        m.put("serviceOrTierType", a.getServiceOrTierType());
        m.put("city", safe(a.getCity()));
        m.put("startDate", a.getStartDate() != null ? a.getStartDate().toString() : "");
        m.put("endDate", a.getEndDate() != null ? a.getEndDate().toString() : "");
        m.put("deliverables", safe(a.getDeliverables()));
        m.put("brandLogoUrl", safe(a.getBrandLogoUrl()));
        m.put("attachedPromoVideosJson", safe(a.getAttachedPromoVideosJson()));
        m.put("agreedAmount", a.getAgreedAmount());
        m.put("gstRate", a.getGstRate());
        m.put("gstType", a.getGstType());
        m.put("cgstAmount", a.getCgstAmount());
        m.put("sgstAmount", a.getSgstAmount());
        m.put("igstAmount", a.getIgstAmount());
        m.put("gstAmount", a.getGstAmount());
        m.put("totalAmountWithGst", a.getTotalAmountWithGst());
        m.put("amountPaid", a.getAmountPaid());
        m.put("remainingBalance", a.getRemainingBalance());
        m.put("advancePaid", a.isAdvancePaid());
        m.put("status", a.getStatus());
        m.put("brand_signed", a.isBrandSigned());
        m.put("brandSignedBy", safe(a.getBrandSignedBy()));
        m.put("brandSignedAt", a.getBrandSignedAt() != null ? a.getBrandSignedAt().toString() : "");
        m.put("event_company_signed", a.isEventCompanySigned());
        m.put("eventCompanySignedBy", safe(a.getEventCompanySignedBy()));
        m.put("eventCompanySignedAt", a.getEventCompanySignedAt() != null ? a.getEventCompanySignedAt().toString() : "");
        m.put("proofMediaUrl", safe(a.getProofMediaUrl()));
        m.put("proofNotes", safe(a.getProofNotes()));
        m.put("proofUploadedAt", a.getProofUploadedAt() != null ? a.getProofUploadedAt().toString() : "");
        m.put("proofApproved", a.isProofApproved());
        m.put("proofApprovedAt", a.getProofApprovedAt() != null ? a.getProofApprovedAt().toString() : "");
        m.put("proofFeedbackNotes", safe(a.getProofFeedbackNotes()));
        m.put("paymentStatus", a.getPaymentStatus());
        m.put("paymentMode", safe(a.getPaymentMode()));
        m.put("paymentRef", safe(a.getPaymentRef()));
        m.put("paidAt", a.getPaidAt() != null ? a.getPaidAt().toString() : "");
        m.put("offlineConfirmedByEventCompany", a.isOfflineConfirmedByEventCompany());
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

    private synchronized String generateNextCode() {
        int max = 0;
        for (EventAgreement a : agreements.findAll()) {
            String code = safe(a.getAgreementCode()).toUpperCase(Locale.ROOT);
            if (code.startsWith("EW-EVT-")) {
                try {
                    int n = Integer.parseInt(code.substring(7).trim());
                    if (n > max) max = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        return String.format("EW-EVT-%04d", max + 1);
    }

    private String generateInvoiceNumber(EventAgreement a) {
        int year = LocalDate.now().getYear();
        String suffix = a.getAgreementCode().replace("EW-EVT-", "");
        return "INV-" + year + "-" + suffix;
    }

    private void writeBillingInvoice(EventAgreement a, BigDecimal paidAmount, String status) {
        try {
            Optional<BrandProfile> bpOpt = resolveBrandProfile(a.getBrandCompanyName(), a.getBrandEmail());
            if (bpOpt.isEmpty()) return;
            Long brandId = bpOpt.get().getId();
            String invNo = firstNonBlank(a.getInvoiceNumber(), generateInvoiceNumber(a));
            PaymentInvoice inv = new PaymentInvoice();
            inv.setBrandId(brandId);
            inv.setInvoiceNumber(invNo);
            BigDecimal base = paidAmount.divide(new BigDecimal("1.18"), 2, RoundingMode.HALF_UP);
            inv.setSubtotal(base);
            inv.setGstAmount(paidAmount.subtract(base));
            inv.setTdsAmount(BigDecimal.ZERO);
            inv.setTotalAmount(paidAmount);
            inv.setStatus(status);
            inv.setCreatedAt(LocalDateTime.now());
            invoices.save(inv);
        } catch (Exception ignored) {}
    }

    private EventAgreement requireForBrand(BrandProfile brand, String code) {
        EventAgreement a = agreements.findByAgreementCodeIgnoreCase(safe(code))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event Agreement not found: " + code));
        boolean emailMatch = !safe(brand.getAccountEmail()).isBlank() && safe(brand.getAccountEmail()).equalsIgnoreCase(safe(a.getBrandEmail()));
        boolean nameMatch = !safe(brand.getBrandName()).isBlank() && safe(brand.getBrandName()).equalsIgnoreCase(safe(a.getBrandCompanyName()));
        if (!emailMatch && !nameMatch) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This Event Agreement does not belong to your Brand workspace.");
        }
        return a;
    }

    private EventAgreement requireForOrganizer(UserAccount orgUser, String code) {
        EventAgreement a = agreements.findByAgreementCodeIgnoreCase(safe(code))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event Agreement not found: " + code));
        String orgEmail = safe(orgUser.getEmail());
        String orgName = resolveOrganizerCompanyName(orgUser);
        boolean emailMatch = !orgEmail.isBlank() && orgEmail.equalsIgnoreCase(safe(a.getEventCompanyEmail()));
        boolean nameMatch = !orgName.isBlank() && orgName.equalsIgnoreCase(safe(a.getEventCompanyName()));
        if (!emailMatch && !nameMatch) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This Event Agreement does not belong to your Event Company workspace.");
        }
        return a;
    }

    private String resolveOrganizerCompanyName(UserAccount orgUser) {
        if (orgUser == null) return "";
        try {
            Optional<OrganizerProfile> prof = organizerProfiles.findAll().stream()
                    .filter(p -> p.getUserAccount() != null && Objects.equals(p.getUserAccount().getId(), orgUser.getId()))
                    .findFirst();
            if (prof.isPresent() && !safe(prof.get().getCompanyName()).isBlank()) {
                return safe(prof.get().getCompanyName());
            }
        } catch (Exception ignored) {}
        return firstNonBlank(orgUser.getOrganizationName(), orgUser.getFullName(), "");
    }

    private Optional<BrandProfile> resolveBrandProfile(String brandName, String brandEmail) {
        return brandProfiles.findAll().stream()
                .filter(b -> (!safe(brandEmail).isBlank() && safe(brandEmail).equalsIgnoreCase(safe(b.getAccountEmail())))
                        || (!safe(brandName).isBlank() && safe(brandName).equalsIgnoreCase(safe(b.getBrandName()))))
                .findFirst();
    }

    private void notifyBrand(String brandName, String brandEmail, String title, String message) {
        try {
            resolveBrandProfile(brandName, brandEmail).ifPresent(b -> {
                Notification n = new Notification();
                n.setBrandId(b.getId());
                n.setType("EVENT_AGREEMENT");
                n.setMessage(title + " — " + message);
                n.setRead(false);
                brandNotifications.save(n);
            });
        } catch (Exception ignored) {}
    }

    private void notifyEventCompany(String orgEmail, String title, String message) {
        if (safe(orgEmail).isBlank()) return;
        try {
            userAccounts.findByEmailIgnoreCase(orgEmail).ifPresent(acc -> {
                vendorNotifications.save(new VendorNotification(acc, title, message, "EVENT_AGREEMENT", null));
            });
        } catch (Exception ignored) {}
    }

    private static boolean isFullyPaid(EventAgreement a) {
        return a.getRemainingBalance() != null && a.getRemainingBalance().compareTo(BigDecimal.ZERO) <= 0
                && a.getTotalAmountWithGst() != null && a.getTotalAmountWithGst().compareTo(BigDecimal.ZERO) > 0;
    }

    private static boolean isSignatureStage(String s) {
        String u = safe(s).toUpperCase(Locale.ROOT);
        return u.equals("PENDING SIGNATURE") || u.equals("AWAITING BRAND COUNTERSIGN") || u.equals("EVENT COMPANY SIGNED");
    }

    private static boolean isBarterTier(String tier) {
        return safe(tier).toLowerCase(Locale.ROOT).contains("barter");
    }

    private static String normalizeServiceType(String s) {
        String low = safe(s).toLowerCase(Locale.ROOT);
        if (low.contains("full")) return "Full Event";
        if (low.contains("venue")) return "Venue";
        return firstNonBlank(s, "Venue");
    }

    private static String safe(String v) { return v == null ? "" : v.trim(); }
    private static String firstNonBlank(String... vals) {
        for (String v : vals) if (v != null && !v.isBlank()) return v.trim();
        return "";
    }
}
