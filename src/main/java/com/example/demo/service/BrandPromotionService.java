package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.PaymentInvoice;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.PaymentInvoiceRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class BrandPromotionService {

    public static final BigDecimal BOOST_FEE_INR = new BigDecimal("999.00");

    private static final Set<String> OFFER_TYPES = Set.of("FIXED_PAID", "BARTER_PREMIERE", "PAID_AFFILIATE");

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PaymentInvoiceRepository paymentInvoiceRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalPlanGuardService planGuardService;

    private final BrandPromotionRequestRepository promoRequestRepo;
    private final BrandProfileRepository brandProfileRepo;
    private final TalentProfileRepository talentRepo;
    private final UserAccountRepository userAccountRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final PlatformPaymentRecordRepository platformPaymentRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.talentplatform.brand.service.BrandProfessionalContractService brandContractService;

    public BrandPromotionService(
            BrandPromotionRequestRepository promoRequestRepo,
            BrandProfileRepository brandProfileRepo,
            TalentProfileRepository talentRepo,
            UserAccountRepository userAccountRepo,
            VendorNotificationRepository vendorNotificationRepo,
            PlatformPaymentRecordRepository platformPaymentRepo
    ) {
        this.promoRequestRepo = promoRequestRepo;
        this.brandProfileRepo = brandProfileRepo;
        this.talentRepo = talentRepo;
        this.userAccountRepo = userAccountRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.platformPaymentRepo = platformPaymentRepo;
    }

    public List<Map<String, Object>> listCreators(
            String q,
            String niche,
            String followerTier,
            String language,
            String professionalType
    ) {
        Map<String, TalentProfile> talentByEmail = new LinkedHashMap<>();
        for (TalentProfile t : talentRepo.findAll()) {
            if (t.getAccountEmail() != null && !t.getAccountEmail().isBlank()) {
                talentByEmail.putIfAbsent(t.getAccountEmail().trim().toLowerCase(Locale.ROOT), t);
            }
        }

        List<Map<String, Object>> merged = new ArrayList<>();
        Set<String> seenEmails = new HashSet<>();

        for (UserAccount u : userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.INFLUENCER, UserRole.ACTOR))) {
            if (u.isSuspended()) continue;
            String emailKey = normalizeEmail(u.getEmail());
            if (!seenEmails.add(emailKey)) continue;
            TalentProfile tp = talentByEmail.get(emailKey);
            String typeTag = u.getRole() == UserRole.INFLUENCER ? "INFLUENCER" : "PROFESSIONAL";
            String roleLabel = u.getRole() == UserRole.INFLUENCER
                    ? "Influencer"
                    : nonBlank(u.getProfessionalCategory(), "Entertainment Professional");
            long followers = tp != null && tp.getFollowerCount() != null ? tp.getFollowerCount() : 15000L;
            BigDecimal eng = tp != null && tp.getEngagementRate() != null ? tp.getEngagementRate() : new BigDecimal("4.2");
            BigDecimal rate = tp != null && tp.getBaseRate() != null ? tp.getBaseRate() : new BigDecimal("5000");

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("influencerId", u.getId());
            m.put("talentProfileId", tp != null ? tp.getId() : null);
            m.put("professionalType", typeTag);
            m.put("fullName", u.getFullName());
            m.put("category", tp != null ? nonBlank(tp.getCategory(), roleLabel) : roleLabel);
            m.put("niche", tp != null ? nonBlank(tp.getSpecialty(), tp.getCategory()) : roleLabel);
            m.put("city", nonBlank(u.getCity(), tp != null ? tp.getCity() : "India"));
            m.put("languages", tp != null ? nonBlank(tp.getLanguages(), "Hindi, English") : "Hindi, English");
            m.put("followerCount", followers);
            m.put("followerTier", computeFollowerTier(followers));
            m.put("engagementRate", eng);
            m.put("baseRate", rate);
            m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
            m.put("bio", nonBlank(u.getPortfolioOrBio(), tp != null ? tp.getBio() : ""));
            merged.add(m);
        }

        for (TalentProfile tp : talentRepo.findAll()) {
            String emailKey = normalizeEmail(tp.getAccountEmail());
            if (emailKey.isEmpty() || seenEmails.contains(emailKey)) continue;
            seenEmails.add(emailKey);
            long followers = tp.getFollowerCount() != null ? tp.getFollowerCount() : 12000L;
            boolean isInf = tp.getCategory() != null && tp.getCategory().toLowerCase(Locale.ROOT).contains("influencer");
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("influencerId", null);
            m.put("talentProfileId", tp.getId());
            m.put("professionalType", isInf ? "INFLUENCER" : "PROFESSIONAL");
            m.put("fullName", tp.getFullName());
            m.put("category", nonBlank(tp.getCategory(), "Creator"));
            m.put("niche", nonBlank(tp.getSpecialty(), tp.getCategory()));
            m.put("city", nonBlank(tp.getCity(), "India"));
            m.put("languages", nonBlank(tp.getLanguages(), "Hindi, English"));
            m.put("followerCount", followers);
            m.put("followerTier", computeFollowerTier(followers));
            m.put("engagementRate", tp.getEngagementRate() != null ? tp.getEngagementRate() : new BigDecimal("4.0"));
            m.put("baseRate", tp.getBaseRate() != null ? tp.getBaseRate() : new BigDecimal("4000"));
            m.put("verified", tp.isVerified());
            m.put("bio", nonBlank(tp.getBio(), ""));
            merged.add(m);
        }

        String qNorm = str(q).toLowerCase(Locale.ROOT);
        String nicheNorm = str(niche).toLowerCase(Locale.ROOT);
        String tierNorm = str(followerTier).toUpperCase(Locale.ROOT);
        String langNorm = str(language).toLowerCase(Locale.ROOT);
        String typeNorm = str(professionalType).toUpperCase(Locale.ROOT);

        return merged.stream().filter(m -> {
            if (!typeNorm.isEmpty() && !"ALL".equals(typeNorm) && !typeNorm.equals(String.valueOf(m.get("professionalType")))) {
                return false;
            }
            if (!qNorm.isEmpty()) {
                String hay = (m.get("fullName") + " " + m.get("niche") + " " + m.get("city") + " " + m.get("bio")).toLowerCase(Locale.ROOT);
                if (!hay.contains(qNorm)) return false;
            }
            if (!nicheNorm.isEmpty()) {
                String nHay = (m.get("niche") + " " + m.get("category")).toLowerCase(Locale.ROOT);
                if (!nHay.contains(nicheNorm)) return false;
            }
            if (!tierNorm.isEmpty() && !"ALL".equals(tierNorm) && !tierNorm.equals(String.valueOf(m.get("followerTier")))) {
                return false;
            }
            if (!langNorm.isEmpty() && !String.valueOf(m.get("languages")).toLowerCase(Locale.ROOT).contains(langNorm)) {
                return false;
            }
            return true;
        }).toList();
    }

    public List<Map<String, Object>> listBrandRequests(Long brandId) {
        return enrichRequests(promoRequestRepo.findByBrandIdOrderByIsBoostedDescIdDesc(brandId));
    }

    @Transactional
    public Map<String, Object> sendPromotionRequest(Long brandId, Map<String, Object> body) {
        BrandProfile brand = brandProfileRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand workspace not found."));
        Long influencerId = parseLong(body.get("influencerId"));
        Long talentProfileId = parseLong(body.get("talentProfileId"));

        TalentProfile talent = talentProfileId != null ? talentRepo.findById(talentProfileId).orElse(null) : null;
        UserAccount creatorUser = influencerId != null && influencerId > 0 ? userAccountRepo.findById(influencerId).orElse(null) : null;

        if (creatorUser == null && talent != null && talent.getAccountEmail() != null) {
            String em = normalizeEmail(talent.getAccountEmail());
            creatorUser = userAccountRepo.findByEmailAndRole(em, UserRole.INFLUENCER)
                    .or(() -> userAccountRepo.findByEmailAndRole(em, UserRole.ACTOR))
                    .orElse(null);
        }
        if (talent == null && creatorUser != null && creatorUser.getEmail() != null) {
            talent = talentRepo.findByAccountEmailIgnoreCase(creatorUser.getEmail()).orElse(null);
        }
        if (creatorUser == null && talent == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid influencerId or talentProfileId is required.");
        }

        String campaignTitle = str(body.get("campaignTitle"));
        if (campaignTitle.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campaign / Product Title is required.");
        }
        String deliverables = nonBlank(str(body.get("deliverables")), "Instagram Reel");
        String offerType = nonBlank(str(body.get("offerType")), "FIXED_PAID").toUpperCase(Locale.ROOT);
        if (!OFFER_TYPES.contains(offerType)) offerType = "FIXED_PAID";

        BigDecimal offerAmount = parseBigDecimal(body.get("offerAmount"));
        if (offerAmount == null || offerAmount.compareTo(BigDecimal.ZERO) < 0) offerAmount = BigDecimal.ZERO;

        BrandPromotionRequest req = new BrandPromotionRequest();
        req.setRequestCode("BPR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        req.setBrandId(brand.getId());
        req.setInfluencerId(creatorUser != null ? creatorUser.getId() : -talent.getId());
        req.setTalentProfileId(talent != null ? talent.getId() : null);
        req.setCampaignTitle(truncate(campaignTitle, 200));
        req.setMediaKitUrl(truncate(str(body.get("mediaKitUrl")), 500));
        req.setDeliverables(truncate(deliverables, 200));
        req.setTargetLanguage(truncate(str(body.get("targetLanguage")), 80));
        req.setTargetRegion(truncate(str(body.get("targetRegion")), 120));
        req.setOfferType(offerType);
        req.setOfferAmount(offerAmount);
        req.setCustomBrief(str(body.get("customBrief")));
        req.setMandatoryHashtags(truncate(str(body.get("mandatoryHashtags")), 500));
        String expiryStr = str(body.get("contractExpiryDate"));
        if (!expiryStr.isBlank()) {
            try { req.setContractExpiryDate(LocalDate.parse(expiryStr)); } catch (Exception ignored) {}
        }
        req.setStatus("REQUEST_SENT");
        req.setPaymentStatus(("BARTER_PREMIERE".equals(offerType) || offerAmount.compareTo(BigDecimal.ZERO) == 0) ? "BARTER_CONFIRMED" : "UNPAID");
        req.setBoosted(false);
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());

        BrandPromotionRequest saved = promoRequestRepo.save(req);
        if (creatorUser != null) {
            vendorNotificationRepo.save(new VendorNotification(
                    creatorUser,
                    "New Brand Promotion Request: " + saved.getCampaignTitle(),
                    nonBlank(brand.getBrandName(), "Brand") + " invited you for " + saved.getDeliverables()
                            + (offerAmount.compareTo(BigDecimal.ZERO) > 0 ? " (Offer: ₹" + offerAmount.toPlainString() + ")" : " (Barter / Gift Invite)"),
                    "BRAND_PROMOTION_REQUEST",
                    saved.getId()
            ));
        }
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> requestRevision(Long brandId, Long requestId, String notes) {
        BrandPromotionRequest req = promoRequestRepo.findByIdAndBrandId(requestId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        req.setStatus("CHANGES_REQUESTED");
        req.setRevisionNotes(truncate(nonBlank(notes, "Please adjust brand talking points & hashtags."), 1500));
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        notifyCreator(saved, "Revision Requested: " + saved.getCampaignTitle(), saved.getRevisionNotes(), "BRAND_PROMO_REVISION");
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> approveAndReleasePayment(Long brandId, Long requestId, Map<String, Object> body) {
        BrandPromotionRequest req = promoRequestRepo.findByIdAndBrandId(requestId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        BigDecimal amt = req.getOfferAmount() != null ? req.getOfferAmount() : BigDecimal.ZERO;
        if (amt.compareTo(BigDecimal.ZERO) > 0
                && !"BARTER_PREMIERE".equalsIgnoreCase(req.getOfferType())
                && !"ESCROW_FUNDED".equalsIgnoreCase(req.getPaymentStatus())
                && !"RELEASED".equalsIgnoreCase(req.getPaymentStatus())) {
            throw new ResponseStatusException(HttpStatus.PAYMENT_REQUIRED,
                    "Fund campaign escrow via Razorpay before approving & releasing payment.");
        }
        String liveUrl = str(body.get("livePostUrl"));
        if (!liveUrl.isBlank()) req.setLivePostUrl(truncate(liveUrl, 500));
        Long reach = parseLong(body.get("postReachViews"));
        if (reach != null && reach >= 0) req.setPostReachViews(reach);

        if ("ESCROW_FUNDED".equalsIgnoreCase(req.getPaymentStatus())) {
            req.setPaymentStatus("RELEASED");
            recordEscrowRelease(brandId, req);
        }
        boolean paymentCompleted = "RELEASED".equalsIgnoreCase(req.getPaymentStatus())
                || "PAID".equalsIgnoreCase(req.getPaymentStatus())
                || "BARTER_CONFIRMED".equalsIgnoreCase(req.getPaymentStatus());
        boolean markCompleted = paymentCompleted
                || Boolean.TRUE.equals(body.get("complete"))
                || "COMPLETED".equalsIgnoreCase(str(body.get("status")));
        req.setStatus(markCompleted ? "COMPLETED" : "APPROVED_LIVE");
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        notifyCreator(saved,
                "Brand Promotion Approved & Payment Released: " + saved.getCampaignTitle(),
                "Your promotion deliverable is approved. Payment status: " + saved.getPaymentStatus() + ".",
                "BRAND_PROMO_RELEASED");
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> logReachAndComplete(Long brandId, Long requestId, Map<String, Object> body) {
        BrandPromotionRequest req = promoRequestRepo.findByIdAndBrandId(requestId, brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        Long reach = parseLong(body.get("postReachViews"));
        if (reach != null && reach >= 0) req.setPostReachViews(reach);
        String liveUrl = str(body.get("livePostUrl"));
        if (!liveUrl.isBlank()) req.setLivePostUrl(truncate(liveUrl, 500));
        req.setStatus("COMPLETED");
        if ("ESCROW_FUNDED".equalsIgnoreCase(req.getPaymentStatus())) {
            req.setPaymentStatus("RELEASED");
            recordEscrowRelease(brandId, req);
        }
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        return enrichRequests(List.of(saved)).get(0);
    }

    public BigDecimal resolveEscrowAmount(Long brandId, Long requestId) {
        BrandPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        if (brandId != null && !Objects.equals(req.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Brand promotion request ownership mismatch.");
        }
        BigDecimal amt = req.getOfferAmount();
        if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer amount must be greater than zero for escrow funding.");
        }
        return amt;
    }

    @Transactional
    public Map<String, Object> activateVerifiedEscrow(
            Long brandId,
            Long requestId,
            String razorpayOrderId,
            String razorpayPaymentId,
            BigDecimal amountInr
    ) {
        BrandPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        if (brandId != null && !Objects.equals(req.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Brand promotion request ownership mismatch.");
        }
        req.setPaymentStatus("ESCROW_FUNDED");
        req.setRazorpayOrderId(truncate(razorpayOrderId, 120));
        req.setRazorpayPaymentId(truncate(razorpayPaymentId, 120));
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        notifyCreator(saved, "Escrow Funded for " + saved.getCampaignTitle(),
                "Brand locked ₹" + amountInr.toPlainString() + " in Razorpay escrow. Submit your draft to unlock payout.", "BRAND_PROMO_ESCROW");
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> activateVerifiedBoost(
            Long brandId,
            Long requestId,
            String razorpayOrderId,
            String razorpayPaymentId
    ) {
        BrandPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        if (brandId != null && !Objects.equals(req.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Brand promotion request ownership mismatch.");
        }
        req.setBoosted(true);
        req.setBoostRazorpayOrderId(truncate(razorpayOrderId, 120));
        req.setBoostRazorpayPaymentId(truncate(razorpayPaymentId, 120));
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        notifyCreator(saved, "★ URGENT Featured Brand Promotion: " + saved.getCampaignTitle(),
                "This campaign is pinned to the top of your dashboard with priority payout tracking.", "BRAND_PROMO_BOOST");
        return enrichRequests(List.of(saved)).get(0);
    }

    // ==================== CREATOR-SIDE FLOWS ====================

    public List<Map<String, Object>> listCreatorRequests(UserAccount creatorUser) {
        TalentProfile tp = creatorUser.getEmail() != null
                ? talentRepo.findByAccountEmailIgnoreCase(creatorUser.getEmail()).orElse(null)
                : null;
        List<BrandPromotionRequest> direct = promoRequestRepo.findByInfluencerIdOrderByIsBoostedDescIdDesc(creatorUser.getId());
        if (tp == null) return enrichRequests(direct);

        Set<Long> seen = direct.stream().map(BrandPromotionRequest::getId).collect(Collectors.toSet());
        List<BrandPromotionRequest> all = new ArrayList<>(direct);
        for (BrandPromotionRequest r : promoRequestRepo.findByTalentProfileIdOrderByIsBoostedDescIdDesc(tp.getId())) {
            if (seen.add(r.getId())) all.add(r);
        }
        all.sort((a, b) -> {
            if (a.isBoosted() != b.isBoosted()) return a.isBoosted() ? -1 : 1;
            return Long.compare(b.getId(), a.getId());
        });
        return enrichRequests(all);
    }

    @Transactional
    public Map<String, Object> respondAsCreator(UserAccount creatorUser, Long requestId, String actionRaw) {
        BrandPromotionRequest req = findOwnedCreatorRequest(creatorUser, requestId);
        String action = str(actionRaw).toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(action) || "ACCEPTED".equals(action)) {
            if (!"ACCEPTED".equalsIgnoreCase(req.getStatus()) && planGuardService != null) {
                planGuardService.requirePromotionSlot(creatorUser);
            }
            req.setStatus("ACCEPTED");
        } else if ("DECLINE".equals(action) || "DECLINED".equals(action)) {
            req.setStatus("DECLINED");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use ACCEPT or DECLINE.");
        }
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        if ("ACCEPTED".equalsIgnoreCase(saved.getStatus()) && brandContractService != null) {
            try {
                brandContractService.ensureContractForAcceptedPromotion(saved);
            } catch (Exception ignored) {}
        }
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> submitDeliverableAsCreator(UserAccount creatorUser, Long requestId, Map<String, Object> body) {
        BrandPromotionRequest req = findOwnedCreatorRequest(creatorUser, requestId);
        String draftUrl = str(body.get("draftUrl"));
        String liveUrl = str(body.get("livePostUrl"));
        if (draftUrl.isBlank() && liveUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a draftUrl or livePostUrl.");
        }
        if (!draftUrl.isBlank()) req.setDraftUrl(truncate(draftUrl, 500));
        if (!liveUrl.isBlank()) req.setLivePostUrl(truncate(liveUrl, 500));
        req.setStatus("DRAFT_SUBMITTED");
        req.setUpdatedAt(LocalDateTime.now());
        return enrichRequests(List.of(promoRequestRepo.save(req))).get(0);
    }

    @Transactional
    public Map<String, Object> deletePromotionVideoAsCreator(UserAccount creatorUser, Long requestId) {
        BrandPromotionRequest req = findOwnedCreatorRequest(creatorUser, requestId);
        LocalDate expiry = req.getContractExpiryDate();
        if (expiry == null) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Contract expiry date is not set; promotion video cannot be deleted yet."
            );
        }
        if (LocalDate.now().isBefore(expiry)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Contract expiry date (" + expiry + ") has not been reached yet. You can delete the promotion video on or after " + expiry + "."
            );
        }
        if ((req.getDraftUrl() == null || req.getDraftUrl().isBlank())
                && (req.getLivePostUrl() == null || req.getLivePostUrl().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No promotion video link to delete.");
        }
        req.setDraftUrl(null);
        req.setLivePostUrl(null);
        req.setUpdatedAt(LocalDateTime.now());
        BrandPromotionRequest saved = promoRequestRepo.save(req);
        return enrichRequests(List.of(saved)).get(0);
    }

    // ==================== HELPERS ====================

    private BrandPromotionRequest findOwnedCreatorRequest(UserAccount user, Long requestId) {
        BrandPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand promotion request not found."));
        if (Objects.equals(req.getInfluencerId(), user.getId())) return req;
        TalentProfile tp = user.getEmail() != null ? talentRepo.findByAccountEmailIgnoreCase(user.getEmail()).orElse(null) : null;
        if (tp != null && Objects.equals(req.getTalentProfileId(), tp.getId())) return req;
        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this brand promotion request.");
    }

    private void recordEscrowRelease(Long brandId, BrandPromotionRequest req) {
        UserAccount receiver = req.getInfluencerId() != null && req.getInfluencerId() > 0
                ? userAccountRepo.findById(req.getInfluencerId()).orElse(null)
                : null;
        if (receiver == null && req.getTalentProfileId() != null) {
            TalentProfile tp = talentRepo.findById(req.getTalentProfileId()).orElse(null);
            if (tp != null && tp.getAccountEmail() != null) {
                String em = normalizeEmail(tp.getAccountEmail());
                receiver = userAccountRepo.findByEmailAndRole(em, UserRole.INFLUENCER)
                        .or(() -> userAccountRepo.findByEmailAndRole(em, UserRole.ACTOR))
                        .orElse(null);
            }
        }
        UserAccount payer = brandProfileRepo.findById(brandId)
                .map(b -> userAccountRepo.findByEmailAndRole(normalizeEmail(b.getAccountEmail()), UserRole.BRAND).orElse(null))
                .orElse(null);
        if (payer != null && receiver != null) {
            PlatformPaymentRecord rec = new PlatformPaymentRecord();
            rec.setTransactionReference(truncate(nonBlank(req.getRazorpayPaymentId(), req.getRequestCode()), 40));
            rec.setRelatedModule("BRAND_PROMOTIONS");
            rec.setRelatedRecordId(req.getId());
            rec.setPayer(payer);
            rec.setReceiver(receiver);
            rec.setTotalAmount(req.getOfferAmount());
            rec.setAdvanceAmount(req.getOfferAmount());
            rec.setPaidAmount(req.getOfferAmount());
            rec.setPendingAmount(BigDecimal.ZERO);
            rec.setPaymentMethod("RAZORPAY_ESCROW");
            rec.setPaymentDate(LocalDate.now());
            rec.setPaymentStatus("PAID");
            rec.setDescription(truncate("Brand promotion payout released for " + req.getCampaignTitle(), 500));
            rec.setCreatedAt(LocalDateTime.now());
            rec.setUpdatedAt(LocalDateTime.now());
            platformPaymentRepo.save(rec);
        }
        if (paymentInvoiceRepo != null && req.getOfferAmount() != null && req.getOfferAmount().compareTo(BigDecimal.ZERO) > 0) {
            String invNo = "INV-BPR-" + LocalDate.now().getYear() + "-" + String.format("%03d", req.getId());
            boolean exists = paymentInvoiceRepo.findByBrandIdOrderByCreatedAtDesc(brandId).stream()
                    .anyMatch(inv -> invNo.equalsIgnoreCase(inv.getInvoiceNumber()));
            if (!exists) {
                BigDecimal base = req.getOfferAmount();
                BigDecimal gst = base.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP);
                PaymentInvoice inv = new PaymentInvoice();
                inv.setBrandId(brandId);
                inv.setInvoiceNumber(invNo);
                inv.setSubtotal(base);
                inv.setGstAmount(gst);
                inv.setTdsAmount(BigDecimal.ZERO);
                inv.setTotalAmount(base.add(gst));
                inv.setStatus("PAID");
                inv.setCreatedAt(LocalDateTime.now());
                paymentInvoiceRepo.save(inv);
            }
        }
    }

    private void notifyCreator(BrandPromotionRequest req, String title, String msg, String type) {
        UserAccount target = req.getInfluencerId() != null && req.getInfluencerId() > 0
                ? userAccountRepo.findById(req.getInfluencerId()).orElse(null)
                : null;
        if (target == null && req.getTalentProfileId() != null) {
            TalentProfile tp = talentRepo.findById(req.getTalentProfileId()).orElse(null);
            if (tp != null && tp.getAccountEmail() != null) {
                String em = normalizeEmail(tp.getAccountEmail());
                target = userAccountRepo.findByEmailAndRole(em, UserRole.INFLUENCER)
                        .or(() -> userAccountRepo.findByEmailAndRole(em, UserRole.ACTOR))
                        .orElse(null);
            }
        }
        if (target != null) {
            vendorNotificationRepo.save(new VendorNotification(target, title, msg, type, req.getId()));
        }
    }

    private List<Map<String, Object>> enrichRequests(List<BrandPromotionRequest> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Long, BrandProfile> brandMap = brandProfileRepo.findAll().stream()
                .collect(Collectors.toMap(BrandProfile::getId, Function.identity()));
        Map<Long, UserAccount> userMap = userAccountRepo.findAll().stream()
                .collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Map<Long, TalentProfile> talentMap = talentRepo.findAll().stream()
                .collect(Collectors.toMap(TalentProfile::getId, Function.identity()));

        return rows.stream().map(r -> {
            BrandProfile brand = brandMap.get(r.getBrandId());
            UserAccount infUser = r.getInfluencerId() != null && r.getInfluencerId() > 0 ? userMap.get(r.getInfluencerId()) : null;
            TalentProfile tp = r.getTalentProfileId() != null ? talentMap.get(r.getTalentProfileId()) : null;
            if (tp == null && infUser != null && infUser.getEmail() != null) {
                tp = talentRepo.findByAccountEmailIgnoreCase(infUser.getEmail()).orElse(null);
            }
            long followers = tp != null && tp.getFollowerCount() != null ? tp.getFollowerCount() : 15000L;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("requestCode", r.getRequestCode());
            m.put("brandId", r.getBrandId());
            m.put("brandName", brand != null ? nonBlank(brand.getBrandName(), "Brand") : "Brand");
            m.put("influencerId", r.getInfluencerId());
            m.put("talentProfileId", r.getTalentProfileId());
            m.put("influencerName", tp != null ? tp.getFullName() : (infUser != null ? infUser.getFullName() : "Creator"));
            m.put("influencerNiche", tp != null ? nonBlank(tp.getSpecialty(), tp.getCategory()) : "Creator");
            m.put("followerCount", followers);
            m.put("followerTier", computeFollowerTier(followers));
            m.put("campaignTitle", r.getCampaignTitle());
            m.put("mediaKitUrl", nonBlank(r.getMediaKitUrl(), ""));
            m.put("deliverables", r.getDeliverables());
            m.put("targetLanguage", nonBlank(r.getTargetLanguage(), ""));
            m.put("targetRegion", nonBlank(r.getTargetRegion(), ""));
            m.put("offerType", r.getOfferType());
            m.put("offerAmount", r.getOfferAmount());
            m.put("customBrief", nonBlank(r.getCustomBrief(), ""));
            m.put("mandatoryHashtags", nonBlank(r.getMandatoryHashtags(), ""));
            m.put("status", r.getStatus());
            m.put("draftUrl", nonBlank(r.getDraftUrl(), ""));
            m.put("livePostUrl", nonBlank(r.getLivePostUrl(), ""));
            LocalDate expiry = r.getContractExpiryDate();
            boolean expired = expiry != null && !LocalDate.now().isBefore(expiry);
            boolean hasVideo = (r.getDraftUrl() != null && !r.getDraftUrl().isBlank())
                    || (r.getLivePostUrl() != null && !r.getLivePostUrl().isBlank());
            m.put("contractExpiryDate", expiry != null ? expiry.toString() : "");
            m.put("contractExpired", expired);
            m.put("canDeleteVideo", expired && hasVideo);
            m.put("postReachViews", r.getPostReachViews() != null ? r.getPostReachViews() : 0L);
            m.put("revisionNotes", nonBlank(r.getRevisionNotes(), ""));
            m.put("paymentStatus", r.getPaymentStatus());
            m.put("razorpayOrderId", nonBlank(r.getRazorpayOrderId(), ""));
            m.put("razorpayPaymentId", nonBlank(r.getRazorpayPaymentId(), ""));
            m.put("isBoosted", r.isBoosted());
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : null);
            m.put("updatedAt", r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : null);
            return m;
        }).toList();
    }

    private static String computeFollowerTier(long followers) {
        if (followers >= 1_000_000L) return "MEGA";
        if (followers >= 100_000L) return "MACRO";
        if (followers >= 10_000L) return "MICRO";
        return "NANO";
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private static String nonBlank(String a, String b) {
        return (a != null && !a.isBlank()) ? a : (b == null ? "" : b);
    }

    private static String truncate(String s, int max) {
        if (s == null) return null;
        return s.length() <= max ? s : s.substring(0, max);
    }

    private static Long parseLong(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }

    private static BigDecimal parseBigDecimal(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
}
