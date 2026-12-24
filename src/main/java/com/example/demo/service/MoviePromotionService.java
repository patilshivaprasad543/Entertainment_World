package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.TalentProfileRepository;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import in.sp.main.service.NotificationService;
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
public class MoviePromotionService {

    public static final BigDecimal BOOST_FEE_INR = new BigDecimal("999.00");
    private static final Set<String> DELIVERABLE_TYPES = Set.of(
            "Instagram Reel", "YouTube Short", "Trailer Reaction", "Story Shoutout", "Event Appearance"
    );
    private static final Set<String> OFFER_TYPES = Set.of("FIXED_PAID", "BARTER_PREMIERE", "PAID_AFFILIATE");

    private final PromotionCampaignRepository campaignRepo;
    private final InfluencerPromotionRequestRepository promoRequestRepo;
    private final UserAccountRepository userAccountRepo;
    private final TalentProfileRepository talentRepo;
    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;
    private final VendorNotificationRepository vendorNotificationRepo;
    private final NotificationService companyNotificationService;
    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private PlatformPaymentRecordRepository platformPaymentRepo;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalPlanGuardService planGuardService;

    public MoviePromotionService(
            PromotionCampaignRepository campaignRepo,
            InfluencerPromotionRequestRepository promoRequestRepo,
            UserAccountRepository userAccountRepo,
            TalentProfileRepository talentRepo,
            CastingCompanyRepository companyRepo,
            CastingProjectRepository projectRepo,
            VendorNotificationRepository vendorNotificationRepo,
            NotificationService companyNotificationService,
            PlatformPaymentRecordRepository platformPaymentRepo
    ) {
        this.campaignRepo = campaignRepo;
        this.promoRequestRepo = promoRequestRepo;
        this.userAccountRepo = userAccountRepo;
        this.talentRepo = talentRepo;
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
        this.vendorNotificationRepo = vendorNotificationRepo;
        this.companyNotificationService = companyNotificationService;
        this.platformPaymentRepo = platformPaymentRepo;
    }

    // ==================== INFLUENCER DIRECTORY ====================

    public List<Map<String, Object>> listInfluencers(
            String q,
            String niche,
            String followerTier,
            BigDecimal minEngagement,
            String language
    ) {
        return listInfluencers(q, niche, followerTier, minEngagement, language, "ALL");
    }

    public List<Map<String, Object>> listInfluencers(
            String q,
            String niche,
            String followerTier,
            BigDecimal minEngagement,
            String language,
            String professionalType
    ) {
        Map<String, TalentProfile> talentByEmail = new LinkedHashMap<>();
        for (TalentProfile t : talentRepo.findAll()) {
            if (t.getAccountEmail() != null && !t.getAccountEmail().isBlank()) {
                talentByEmail.putIfAbsent(t.getAccountEmail().trim().toLowerCase(Locale.ROOT), t);
            }
        }
        Map<String, UserAccount> userByEmail = new LinkedHashMap<>();
        for (UserAccount u : userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.INFLUENCER, UserRole.ACTOR))) {
            if (!u.isSuspended() && u.getEmail() != null) {
                userByEmail.putIfAbsent(u.getEmail().trim().toLowerCase(Locale.ROOT), u);
            }
        }

        List<Map<String, Object>> merged = new ArrayList<>();
        Set<String> seenEmails = new HashSet<>();

        // 1. All registered INFLUENCER accounts first
        for (UserAccount u : userAccountRepo.findByRoleInOrderByIdDesc(List.of(UserRole.INFLUENCER))) {
            if (u.isSuspended() || u.getVerificationStatus() == VerificationStatus.REJECTED) continue;
            String email = normalizeEmail(u.getEmail());
            seenEmails.add(email);
            TalentProfile t = talentByEmail.get(email);
            merged.add(toInfluencerCardMap(u, t));
        }

        // 2. Linked TalentProfile creators (skip unlinked legacy demo seeds without accountEmail)
        for (TalentProfile t : talentRepo.findAll()) {
            String email = normalizeEmail(t.getAccountEmail());
            if (email.isBlank() || seenEmails.contains(email)) continue;
            UserAccount u = userByEmail.get(email);
            if (u != null && u.isSuspended()) continue;
            seenEmails.add(email);
            merged.add(toInfluencerCardMap(u, t));
        }

        String qF = str(q).toLowerCase(Locale.ROOT);
        String nF = str(niche).toLowerCase(Locale.ROOT);
        String tierF = str(followerTier).toUpperCase(Locale.ROOT);
        String langF = str(language).toLowerCase(Locale.ROOT);
        String ptF = str(professionalType).toUpperCase(Locale.ROOT);
        if ("ACTORS".equals(ptF)) ptF = "ACTOR";
        if ("INFLUENCERS".equals(ptF)) ptF = "INFLUENCER";
        final String profFilter = ptF;

        return merged.stream()
                .filter(m -> {
                    if (!profFilter.isBlank() && !"ALL".equals(profFilter)) {
                        if (!profFilter.equalsIgnoreCase(String.valueOf(m.get("professionalType")))) return false;
                    }
                    if (!qF.isBlank()) {
                        String hay = (m.get("fullName") + " " + m.get("niche") + " " + m.get("city") + " " + m.get("bio") + " " + m.get("languages")).toLowerCase(Locale.ROOT);
                        if (!hay.contains(qF)) return false;
                    }
                    if (!nF.isBlank()) {
                        String nHay = (m.get("niche") + " " + m.get("category")).toLowerCase(Locale.ROOT);
                        if (!nHay.contains(nF)) return false;
                    }
                    if (!tierF.isBlank() && !"ALL".equals(tierF)) {
                        if (!tierF.equalsIgnoreCase(String.valueOf(m.get("followerTier")))) return false;
                    }
                    if (minEngagement != null && minEngagement.compareTo(BigDecimal.ZERO) > 0) {
                        BigDecimal eng = (BigDecimal) m.get("engagementRate");
                        if (eng == null || eng.compareTo(minEngagement) < 0) return false;
                    }
                    if (!langF.isBlank()) {
                        if (!String.valueOf(m.get("languages")).toLowerCase(Locale.ROOT).contains(langF)) return false;
                    }
                    return true;
                })
                .sorted((a, b) -> {
                    boolean av = Boolean.TRUE.equals(a.get("verified"));
                    boolean bv = Boolean.TRUE.equals(b.get("verified"));
                    if (av != bv) return av ? -1 : 1;
                    long fa = ((Number) a.getOrDefault("followerCount", 0L)).longValue();
                    long fb = ((Number) b.getOrDefault("followerCount", 0L)).longValue();
                    return Long.compare(fb, fa);
                })
                .toList();
    }

    // ==================== CAMPAIGN BRIEFS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyCampaigns(CastingCompany company) {
        return campaignRepo.findByCastingCompanyIdOrderByIdDesc(company.getId()).stream()
                .map(this::toCampaignMap)
                .toList();
    }

    @Transactional
    public Map<String, Object> createCampaign(CastingCompany company, Map<String, Object> body) {
        String movieTitle = str(body.get("movieTitle"));
        if (movieTitle.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie / Project Name is required.");
        }
        String deliverable = nonBlank(str(body.get("deliverableType")), "Instagram Reel");
        if (!DELIVERABLE_TYPES.contains(deliverable)) {
            deliverable = truncate(deliverable, 80);
        }
        String offerType = nonBlank(str(body.get("offerType")), "FIXED_PAID").toUpperCase(Locale.ROOT);
        if (!OFFER_TYPES.contains(offerType)) offerType = "FIXED_PAID";

        BigDecimal budget = parseBigDecimal(body.get("budgetPerInfluencer"));
        if (budget == null || budget.compareTo(BigDecimal.ZERO) < 0) budget = BigDecimal.ZERO;

        PromotionCampaign c = new PromotionCampaign();
        c.setCampaignCode("MPC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        c.setCastingCompanyId(company.getId());
        c.setProjectId(parseLong(body.get("projectId")));
        c.setMovieTitle(truncate(movieTitle, 200));
        c.setPosterOrMediaKitUrl(truncate(str(body.get("posterOrMediaKitUrl")), 500));
        String dateStr = str(body.get("releaseOrAuditionDate"));
        if (!dateStr.isBlank()) {
            try { c.setReleaseOrAuditionDate(LocalDate.parse(dateStr)); } catch (Exception ignored) {}
        }
        String expiryStr = str(body.get("contractExpiryDate"));
        if (!expiryStr.isBlank()) {
            try { c.setContractExpiryDate(LocalDate.parse(expiryStr)); } catch (Exception ignored) {}
        }
        c.setDeliverableType(deliverable);
        c.setTargetLanguage(truncate(str(body.get("targetLanguage")), 80));
        c.setTargetRegion(truncate(str(body.get("targetRegion")), 120));
        c.setOfferType(offerType);
        c.setBudgetPerInfluencer(budget);
        c.setGuidelines(str(body.get("guidelines")));
        c.setTalkingPoints(str(body.get("talkingPoints")));
        c.setMandatoryHashtags(truncate(str(body.get("mandatoryHashtags")), 500));
        c.setStatus("ACTIVE");
        c.setCreatedAt(LocalDateTime.now());
        c.setUpdatedAt(LocalDateTime.now());
        return toCampaignMap(campaignRepo.save(c));
    }

    // ==================== PROMOTION REQUESTS & PIPELINE (CASTING) ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listCompanyRequests(CastingCompany company) {
        return enrichRequests(promoRequestRepo.findByCastingCompanyIdOrderByIsBoostedDescIdDesc(company.getId()));
    }

    @Transactional
    public Map<String, Object> sendPromotionRequest(CastingCompany company, Map<String, Object> body) {
        Long campaignId = parseLong(body.get("campaignId"));
        PromotionCampaign camp = campaignId != null
                ? campaignRepo.findByIdAndCastingCompanyId(campaignId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion campaign not found."))
                : null;

        Long influencerId = parseLong(body.get("influencerId"));
        Long talentProfileId = parseLong(body.get("talentProfileId"));

        InfluencerPromotionRequest saved = createAndNotifyRequest(company, camp, influencerId, talentProfileId, body);
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> inviteInfluencersToCampaign(CastingCompany company, Long campaignId, Map<String, Object> body) {
        PromotionCampaign camp = campaignRepo.findByIdAndCastingCompanyId(campaignId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion campaign not found."));

        List<Map<String, Object>> targets = extractTargets(body);
        if (targets.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one influencer to invite.");
        }

        List<InfluencerPromotionRequest> existing = promoRequestRepo.findByCastingCompanyIdOrderByIsBoostedDescIdDesc(company.getId());
        Set<Long> alreadyInvitedInfluencerIds = new HashSet<>();
        Set<Long> alreadyInvitedTalentIds = new HashSet<>();
        for (InfluencerPromotionRequest r : existing) {
            if (Objects.equals(r.getCampaignId(), camp.getId()) && !"DECLINED".equalsIgnoreCase(r.getStatus())) {
                if (r.getInfluencerId() != null) alreadyInvitedInfluencerIds.add(r.getInfluencerId());
                if (r.getTalentProfileId() != null) alreadyInvitedTalentIds.add(r.getTalentProfileId());
            }
        }

        List<InfluencerPromotionRequest> created = new ArrayList<>();
        int skippedCount = 0;
        for (Map<String, Object> target : targets) {
            Long infId = parseLong(target.get("influencerId"));
            Long tpId = parseLong(target.get("talentProfileId"));
            if ((infId != null && alreadyInvitedInfluencerIds.contains(infId))
                    || (tpId != null && alreadyInvitedTalentIds.contains(tpId))) {
                skippedCount++;
                continue;
            }
            InfluencerPromotionRequest saved = createAndNotifyRequest(company, camp, infId, tpId, Map.of());
            if (saved.getInfluencerId() != null) alreadyInvitedInfluencerIds.add(saved.getInfluencerId());
            if (saved.getTalentProfileId() != null) alreadyInvitedTalentIds.add(saved.getTalentProfileId());
            created.add(saved);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("campaignId", camp.getId());
        res.put("campaignCode", camp.getCampaignCode());
        res.put("movieTitle", camp.getMovieTitle());
        res.put("invitedCount", created.size());
        res.put("skippedCount", skippedCount);
        res.put("requests", enrichRequests(created));
        return res;
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> extractTargets(Map<String, Object> body) {
        if (body == null) return List.of();
        Object rawTargets = body.get("targets");
        List<Map<String, Object>> list = new ArrayList<>();
        if (rawTargets instanceof List<?> items) {
            for (Object item : items) {
                if (item instanceof Map<?, ?> m) {
                    list.add((Map<String, Object>) m);
                }
            }
        }
        if (list.isEmpty() && (body.get("influencerId") != null || body.get("talentProfileId") != null)) {
            Map<String, Object> single = new LinkedHashMap<>();
            single.put("influencerId", body.get("influencerId"));
            single.put("talentProfileId", body.get("talentProfileId"));
            list.add(single);
        }
        return list;
    }

    private InfluencerPromotionRequest createAndNotifyRequest(
            CastingCompany company,
            PromotionCampaign camp,
            Long influencerId,
            Long talentProfileId,
            Map<String, Object> body
    ) {
        TalentProfile talent = talentProfileId != null ? talentRepo.findById(talentProfileId).orElse(null) : null;
        UserAccount influencerUser = influencerId != null && influencerId > 0 ? userAccountRepo.findById(influencerId).orElse(null) : null;

        if (influencerUser == null && talent != null && talent.getAccountEmail() != null) {
            String em = normalizeEmail(talent.getAccountEmail());
            influencerUser = userAccountRepo.findByEmailAndRole(em, UserRole.INFLUENCER)
                    .or(() -> userAccountRepo.findByEmailAndRole(em, UserRole.ACTOR))
                    .orElse(null);
        }
        if (talent == null && influencerUser != null && influencerUser.getEmail() != null) {
            talent = talentRepo.findByAccountEmailIgnoreCase(influencerUser.getEmail()).orElse(null);
        }
        if (influencerUser == null && talent == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Valid influencerId or talentProfileId is required.");
        }

        Long storedInfluencerId = influencerUser != null ? influencerUser.getId() : -talent.getId();

        String movieTitle = nonBlank(str(body.get("movieTitle")), camp != null ? camp.getMovieTitle() : "");
        if (movieTitle.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Movie / Project Title is required.");
        }
        String deliverables = nonBlank(str(body.get("deliverables")), camp != null ? camp.getDeliverableType() : "Instagram Reel");
        String offerType = nonBlank(str(body.get("offerType")), camp != null ? camp.getOfferType() : "FIXED_PAID").toUpperCase(Locale.ROOT);
        if (!OFFER_TYPES.contains(offerType)) offerType = "FIXED_PAID";

        BigDecimal offerAmount = parseBigDecimal(body.get("offerAmount"));
        if (offerAmount == null) offerAmount = camp != null ? camp.getBudgetPerInfluencer() : BigDecimal.ZERO;
        if (offerAmount.compareTo(BigDecimal.ZERO) < 0) offerAmount = BigDecimal.ZERO;

        String brief = nonBlank(str(body.get("customBrief")),
                camp != null ? (nonBlank(camp.getGuidelines(), "") + (notBlank(camp.getTalkingPoints()) ? "\nTalking Points: " + camp.getTalkingPoints() : "")) : "");
        String hashtags = nonBlank(str(body.get("mandatoryHashtags")), camp != null ? camp.getMandatoryHashtags() : "");
        String mediaKit = nonBlank(str(body.get("posterOrMediaKitUrl")), camp != null ? camp.getPosterOrMediaKitUrl() : "");
        String lang = nonBlank(str(body.get("targetLanguage")), camp != null ? camp.getTargetLanguage() : "");
        String region = nonBlank(str(body.get("targetRegion")), camp != null ? camp.getTargetRegion() : "");
        LocalDate releaseDate = camp != null ? camp.getReleaseOrAuditionDate() : null;
        String dateStr = str(body.get("releaseOrAuditionDate"));
        if (!dateStr.isBlank()) {
            try { releaseDate = LocalDate.parse(dateStr); } catch (Exception ignored) {}
        }
        LocalDate contractExpiryDate = camp != null ? camp.getContractExpiryDate() : null;
        String expiryStr = str(body.get("contractExpiryDate"));
        if (!expiryStr.isBlank()) {
            try { contractExpiryDate = LocalDate.parse(expiryStr); } catch (Exception ignored) {}
        }

        InfluencerPromotionRequest req = new InfluencerPromotionRequest();
        req.setRequestCode("IPR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT));
        req.setCampaignId(camp != null ? camp.getId() : null);
        req.setCastingCompanyId(company.getId());
        req.setInfluencerId(storedInfluencerId);
        req.setTalentProfileId(talent != null ? talent.getId() : null);
        req.setMovieTitle(truncate(movieTitle, 200));
        req.setPosterOrMediaKitUrl(truncate(mediaKit, 500));
        req.setReleaseOrAuditionDate(releaseDate);
        req.setContractExpiryDate(contractExpiryDate);
        req.setDeliverables(truncate(deliverables, 200));
        req.setTargetLanguage(truncate(lang, 80));
        req.setTargetRegion(truncate(region, 120));
        req.setOfferType(offerType);
        req.setOfferAmount(offerAmount);
        req.setCustomBrief(brief);
        req.setMandatoryHashtags(truncate(hashtags, 500));
        req.setStatus("REQUEST_SENT");
        req.setPaymentStatus(("BARTER_PREMIERE".equals(offerType) || offerAmount.compareTo(BigDecimal.ZERO) == 0) ? "BARTER_CONFIRMED" : "UNPAID");
        req.setBoosted(false);
        req.setCreatedAt(LocalDateTime.now());
        req.setUpdatedAt(LocalDateTime.now());

        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        if (influencerUser != null) {
            vendorNotificationRepo.save(new VendorNotification(
                    influencerUser,
                    "New Movie Promotion Request: " + saved.getMovieTitle(),
                    company.getCompanyName() + " invited you for " + saved.getDeliverables()
                            + (offerAmount.compareTo(BigDecimal.ZERO) > 0 ? " (Offer: ₹" + offerAmount.toPlainString() + ")" : " (Barter / Premiere Invite)"),
                    "MOVIE_PROMOTION_REQUEST",
                    saved.getId()
            ));
        }

        return saved;
    }

    @Transactional
    public Map<String, Object> undoPromotionRequest(CastingCompany company, Long requestId) {
        InfluencerPromotionRequest req = promoRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        if (!"REQUEST_SENT".equalsIgnoreCase(req.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot undo a request after it has been accepted or processed.");
        }
        if (!"UNPAID".equalsIgnoreCase(req.getPaymentStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot undo a request after payment has been made.");
        }
        if (req.getCreatedAt() != null && LocalDateTime.now().isAfter(req.getCreatedAt().plusHours(12))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Undo window expired. Requests can only be taken back within 12 hours of sending.");
        }
        String code = req.getRequestCode();
        promoRequestRepo.delete(req);
        return Map.of(
                "undone", true,
                "id", requestId,
                "requestCode", code != null ? code : "",
                "message", "Promotion request " + (code != null ? code : "") + " withdrawn."
        );
    }

    @Transactional
    public Map<String, Object> requestRevision(CastingCompany company, Long requestId, String notes) {
        InfluencerPromotionRequest req = promoRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        req.setStatus("CHANGES_REQUESTED");
        req.setRevisionNotes(truncate(nonBlank(notes, "Please revise deliverables per campaign talking points."), 1500));
        req.setUpdatedAt(LocalDateTime.now());
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        notifyInfluencer(saved, "Revision Requested: " + saved.getMovieTitle(),
                company.getCompanyName() + " requested changes on your draft: " + saved.getRevisionNotes(), "MOVIE_PROMO_REVISION");
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> approveAndReleasePayment(CastingCompany company, Long requestId, Map<String, Object> body) {
        InfluencerPromotionRequest req = promoRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));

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

        boolean markCompleted = Boolean.TRUE.equals(body.get("complete")) || "COMPLETED".equalsIgnoreCase(str(body.get("status")));
        req.setStatus(markCompleted ? "COMPLETED" : "APPROVED_LIVE");
        if ("ESCROW_FUNDED".equalsIgnoreCase(req.getPaymentStatus())) {
            req.setPaymentStatus("RELEASED");
            recordEscrowRelease(company, req);
        }
        req.setUpdatedAt(LocalDateTime.now());
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        notifyInfluencer(saved,
                "Campaign Approved" + ("RELEASED".equals(saved.getPaymentStatus()) ? " & Payment Released" : "") + ": " + saved.getMovieTitle(),
                company.getCompanyName() + " approved your deliverable for " + saved.getMovieTitle() + ".",
                "MOVIE_PROMO_APPROVED");
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> logReachAndComplete(CastingCompany company, Long requestId, Map<String, Object> body) {
        InfluencerPromotionRequest req = promoRequestRepo.findByIdAndCastingCompanyId(requestId, company.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        String liveUrl = str(body.get("livePostUrl"));
        if (!liveUrl.isBlank()) req.setLivePostUrl(truncate(liveUrl, 500));
        Long reach = parseLong(body.get("postReachViews"));
        if (reach != null && reach >= 0) req.setPostReachViews(reach);
        if (Boolean.TRUE.equals(body.get("complete"))) {
            req.setStatus("COMPLETED");
        }
        req.setUpdatedAt(LocalDateTime.now());
        return enrichRequests(List.of(promoRequestRepo.save(req))).get(0);
    }

    // ==================== RAZORPAY ESCROW & BOOST FULFILLMENT ====================

    public BigDecimal resolveEscrowAmount(CastingCompany company, Long requestId) {
        InfluencerPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        if (company != null && !Objects.equals(req.getCastingCompanyId(), company.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not own this promotion request.");
        }
        if (req.getOfferAmount() == null || req.getOfferAmount().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Offer amount must be positive for Razorpay escrow funding.");
        }
        return req.getOfferAmount().setScale(2);
    }

    @Transactional
    public Map<String, Object> activateVerifiedEscrow(
            CastingCompany company,
            Long requestId,
            String razorpayOrderId,
            String razorpayPaymentId,
            BigDecimal amountInr
    ) {
        InfluencerPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        if (company != null && !Objects.equals(req.getCastingCompanyId(), company.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Promotion request ownership mismatch.");
        }
        req.setPaymentStatus("ESCROW_FUNDED");
        req.setRazorpayOrderId(truncate(razorpayOrderId, 120));
        req.setRazorpayPaymentId(truncate(razorpayPaymentId, 120));
        req.setUpdatedAt(LocalDateTime.now());
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        CastingCompany comp = company != null ? company : companyRepo.findById(saved.getCastingCompanyId()).orElse(null);
        if (comp != null) {
            companyNotificationService.notifyCompany(comp.getId(), comp.getCompanyEmail(),
                    "Promotion Escrow Funded: " + saved.getRequestCode(),
                    "Razorpay escrow payment " + razorpayPaymentId + " (₹" + amountInr.toPlainString() + ") locked for " + saved.getMovieTitle() + ".");
        }
        notifyInfluencer(saved, "Escrow Funded for " + saved.getMovieTitle(),
                "Studio locked ₹" + amountInr.toPlainString() + " in Razorpay escrow. Submit your draft to unlock payout.", "MOVIE_PROMO_ESCROW");
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> activateVerifiedBoost(
            CastingCompany company,
            Long requestId,
            String razorpayOrderId,
            String razorpayPaymentId
    ) {
        InfluencerPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        if (company != null && !Objects.equals(req.getCastingCompanyId(), company.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Promotion request ownership mismatch.");
        }
        req.setBoosted(true);
        req.setBoostRazorpayOrderId(truncate(razorpayOrderId, 120));
        req.setBoostRazorpayPaymentId(truncate(razorpayPaymentId, 120));
        req.setUpdatedAt(LocalDateTime.now());
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        notifyInfluencer(saved, "★ URGENT Featured Movie Promotion: " + saved.getMovieTitle(),
                "This campaign is pinned to the top of your dashboard with priority payout tracking.", "MOVIE_PROMO_BOOST");
        return enrichRequests(List.of(saved)).get(0);
    }

    // ==================== INFLUENCER-SIDE FLOWS ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listInfluencerRequests(UserAccount influencerUser) {
        TalentProfile tp = talentRepo.findByAccountEmailIgnoreCase(influencerUser.getEmail()).orElse(null);
        List<InfluencerPromotionRequest> direct = promoRequestRepo.findByInfluencerIdOrderByIsBoostedDescIdDesc(influencerUser.getId());
        if (tp != null) {
            Set<Long> seen = direct.stream().map(InfluencerPromotionRequest::getId).collect(Collectors.toSet());
            List<InfluencerPromotionRequest> all = new ArrayList<>(direct);
            for (InfluencerPromotionRequest r : promoRequestRepo.findAll()) {
                if (!seen.contains(r.getId()) && Objects.equals(r.getTalentProfileId(), tp.getId())) {
                    all.add(r);
                }
            }
            all.sort((a, b) -> {
                if (a.isBoosted() != b.isBoosted()) return a.isBoosted() ? -1 : 1;
                return Long.compare(b.getId(), a.getId());
            });
            return enrichRequests(all);
        }
        return enrichRequests(direct);
    }

    @Transactional
    public Map<String, Object> respondAsInfluencer(UserAccount influencerUser, Long requestId, String actionRaw) {
        InfluencerPromotionRequest req = findOwnedInfluencerRequest(influencerUser, requestId);
        String action = str(actionRaw).toUpperCase(Locale.ROOT);
        if ("ACCEPT".equals(action) || "ACCEPTED".equals(action)) {
            if (!"ACCEPTED".equalsIgnoreCase(req.getStatus()) && planGuardService != null) {
                planGuardService.requirePromotionSlot(influencerUser);
            }
            req.setStatus("ACCEPTED");
        } else if ("DECLINE".equals(action) || "DECLINED".equals(action)) {
            req.setStatus("DECLINED");
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Use ACCEPT or DECLINE.");
        }
        req.setUpdatedAt(LocalDateTime.now());
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        companyRepo.findById(saved.getCastingCompanyId()).ifPresent(comp ->
                companyNotificationService.notifyCompany(comp.getId(), comp.getCompanyEmail(),
                        "Influencer " + saved.getStatus() + ": " + saved.getMovieTitle(),
                        influencerUser.getFullName() + " responded " + saved.getStatus() + " to request " + saved.getRequestCode() + "."));
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> submitDeliverableAsInfluencer(UserAccount influencerUser, Long requestId, Map<String, Object> body) {
        InfluencerPromotionRequest req = findOwnedInfluencerRequest(influencerUser, requestId);
        String draftUrl = str(body.get("draftUrl"));
        String liveUrl = str(body.get("livePostUrl"));
        Long reach = parseLong(body.get("postReachViews"));
        if (draftUrl.isBlank() && liveUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a draft video URL or live post URL.");
        }
        if (!draftUrl.isBlank()) {
            req.setDraftUrl(truncate(draftUrl, 500));
            if ("REQUEST_SENT".equals(req.getStatus()) || "ACCEPTED".equals(req.getStatus()) || "CHANGES_REQUESTED".equals(req.getStatus())) {
                req.setStatus("DRAFT_SUBMITTED");
            }
        }
        if (!liveUrl.isBlank()) {
            req.setLivePostUrl(truncate(liveUrl, 500));
            if (req.getDraftUrl() == null || req.getDraftUrl().isBlank()) {
                req.setDraftUrl(truncate(liveUrl, 500));
            }
            if (!"COMPLETED".equals(req.getStatus())) {
                req.setStatus("APPROVED_LIVE");
            }
        }
        if (reach != null && reach >= 0) req.setPostReachViews(reach);
        req.setUpdatedAt(LocalDateTime.now());
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);

        companyRepo.findById(saved.getCastingCompanyId()).ifPresent(comp ->
                companyNotificationService.notifyCompany(comp.getId(), comp.getCompanyEmail(),
                        "Influencer Deliverable Submitted: " + saved.getMovieTitle(),
                        influencerUser.getFullName() + " submitted content for " + saved.getRequestCode() + " (" + saved.getStatus() + ")."));
        return enrichRequests(List.of(saved)).get(0);
    }

    @Transactional
    public Map<String, Object> deletePromotionVideoAsInfluencer(UserAccount influencerUser, Long requestId) {
        InfluencerPromotionRequest req = findOwnedInfluencerRequest(influencerUser, requestId);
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
        InfluencerPromotionRequest saved = promoRequestRepo.save(req);
        return enrichRequests(List.of(saved)).get(0);
    }

    // ==================== HELPERS ====================

    private InfluencerPromotionRequest findOwnedInfluencerRequest(UserAccount influencerUser, Long requestId) {
        InfluencerPromotionRequest req = promoRequestRepo.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion request not found."));
        TalentProfile tp = talentRepo.findByAccountEmailIgnoreCase(influencerUser.getEmail()).orElse(null);
        boolean owns = Objects.equals(req.getInfluencerId(), influencerUser.getId())
                || (tp != null && Objects.equals(req.getTalentProfileId(), tp.getId()));
        if (!owns) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Promotion request does not belong to you.");
        }
        return req;
    }

    private void recordEscrowRelease(CastingCompany company, InfluencerPromotionRequest req) {
        UserAccount receiver = req.getInfluencerId() != null && req.getInfluencerId() > 0
                ? userAccountRepo.findById(req.getInfluencerId()).orElse(null) : null;
        UserAccount payer = userAccountRepo.findByEmailAndRole(normalizeEmail(company.getCompanyEmail()), UserRole.CASTING).orElse(null);
        if (payer != null && receiver != null) {
            PlatformPaymentRecord rec = new PlatformPaymentRecord();
            rec.setTransactionReference(truncate(nonBlank(req.getRazorpayPaymentId(), req.getRequestCode()), 40));
            rec.setRelatedModule("MOVIE_PROMOTION");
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
            rec.setDescription(truncate("Movie Promotion Payout released for " + req.getMovieTitle(), 500));
            rec.setCreatedAt(LocalDateTime.now());
            rec.setUpdatedAt(LocalDateTime.now());
            platformPaymentRepo.save(rec);
        }
    }

    private void notifyInfluencer(InfluencerPromotionRequest req, String title, String msg, String type) {
        if (req.getInfluencerId() != null && req.getInfluencerId() > 0) {
            userAccountRepo.findById(req.getInfluencerId()).ifPresent(u ->
                    vendorNotificationRepo.save(new VendorNotification(u, title, msg, type, req.getId())));
        }
    }

    private Map<String, Object> toInfluencerCardMap(UserAccount u, TalentProfile t) {
        long followers = t != null && t.getFollowerCount() != null ? t.getFollowerCount() : 15000L;
        BigDecimal engagement = t != null && t.getEngagementRate() != null ? t.getEngagementRate() : new BigDecimal("4.2");
        String niche = t != null ? nonBlank(t.getSpecialty(), nonBlank(t.getCategory(), "Creator")) : nonBlank(u != null ? u.getProfessionalCategory() : "", "Influencer");
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("influencerId", u != null ? u.getId() : (t != null ? -t.getId() : 0L));
        m.put("talentProfileId", t != null ? t.getId() : null);
        m.put("fullName", t != null ? t.getFullName() : (u != null ? u.getFullName() : "Creator"));
        m.put("email", u != null ? u.getEmail() : (t != null ? t.getAccountEmail() : ""));
        String resolvedRole = (u != null && u.getRole() != null) ? u.getRole().name() : null;
        String tCat = t != null ? nonBlank(t.getCategory(), "") : "";
        String tSpec = t != null ? nonBlank(t.getSpecialty(), "") : "";
        String profType;
        if ("INFLUENCER".equalsIgnoreCase(resolvedRole)) {
            profType = "INFLUENCER";
        } else if ("ACTOR".equalsIgnoreCase(resolvedRole)) {
            profType = (tCat.toLowerCase(Locale.ROOT).contains("influencer") || tSpec.toLowerCase(Locale.ROOT).contains("influencer"))
                    ? "INFLUENCER" : "ACTOR";
        } else {
            profType = (tCat.toLowerCase(Locale.ROOT).contains("actor") || tSpec.toLowerCase(Locale.ROOT).contains("actor"))
                    ? "ACTOR" : "INFLUENCER";
        }
        m.put("role", profType);
        m.put("professionalType", profType);
        m.put("category", t != null ? nonBlank(t.getCategory(), "Influencer") : ("ACTOR".equals(profType) ? "Actor" : "Influencer"));
        m.put("niche", niche);
        m.put("city", t != null ? nonBlank(t.getCity(), "India") : nonBlank(u != null ? u.getCity() : "", "India"));
        m.put("languages", t != null ? nonBlank(t.getLanguages(), "Hindi, English") : "Hindi, English");
        m.put("followerCount", followers);
        m.put("followerTier", computeFollowerTier(followers));
        m.put("engagementRate", engagement);
        m.put("baseRate", t != null && t.getBaseRate() != null ? t.getBaseRate() : new BigDecimal("10000"));
        m.put("averageRating", t != null && t.getAverageRating() != null ? t.getAverageRating() : 4.5);
        m.put("verified", (t != null && t.isVerified()) || (u != null && u.getVerificationStatus() == VerificationStatus.APPROVED));
        String userPhoto = (u != null && notBlank(u.getProfilePhotoFileName()))
                ? (u.getProfilePhotoFileName().startsWith("/") || u.getProfilePhotoFileName().startsWith("http")
                ? u.getProfilePhotoFileName() : "/uploads/profile-photos/" + u.getProfilePhotoFileName())
                : "";
        m.put("photoUrl", t != null ? nonBlank(t.getPhotoUrl(), userPhoto) : userPhoto);
        m.put("bio", t != null ? nonBlank(t.getBio(), "") : (u != null ? nonBlank(u.getPortfolioOrBio(), "") : ""));
        return m;
    }

    private List<Map<String, Object>> enrichRequests(List<InfluencerPromotionRequest> rows) {
        if (rows.isEmpty()) return List.of();
        Map<Long, CastingCompany> compMap = companyRepo.findAll().stream().collect(Collectors.toMap(CastingCompany::getId, Function.identity()));
        Map<Long, UserAccount> userMap = userAccountRepo.findAll().stream().collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Map<Long, TalentProfile> talentMap = talentRepo.findAll().stream().collect(Collectors.toMap(TalentProfile::getId, Function.identity()));

        return rows.stream().map(r -> {
            CastingCompany comp = compMap.get(r.getCastingCompanyId());
            UserAccount infUser = r.getInfluencerId() != null && r.getInfluencerId() > 0 ? userMap.get(r.getInfluencerId()) : null;
            TalentProfile tp = r.getTalentProfileId() != null ? talentMap.get(r.getTalentProfileId()) : null;
            if (tp == null && infUser != null && infUser.getEmail() != null) {
                tp = talentRepo.findByAccountEmailIgnoreCase(infUser.getEmail()).orElse(null);
            }
            long followers = tp != null && tp.getFollowerCount() != null ? tp.getFollowerCount() : 15000L;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("requestCode", r.getRequestCode());
            m.put("campaignId", r.getCampaignId());
            m.put("castingCompanyId", r.getCastingCompanyId());
            m.put("companyName", comp != null ? comp.getCompanyName() : "Casting Studio");
            m.put("companyCity", comp != null ? nonBlank(comp.getCity(), "") : "");
            m.put("influencerId", r.getInfluencerId());
            m.put("talentProfileId", r.getTalentProfileId());
            m.put("influencerName", tp != null ? tp.getFullName() : (infUser != null ? infUser.getFullName() : "Influencer"));
            m.put("influencerNiche", tp != null ? nonBlank(tp.getSpecialty(), tp.getCategory()) : "Creator");
            m.put("followerCount", followers);
            m.put("followerTier", computeFollowerTier(followers));
            m.put("engagementRate", tp != null && tp.getEngagementRate() != null ? tp.getEngagementRate() : new BigDecimal("4.2"));
            m.put("movieTitle", r.getMovieTitle());
            m.put("posterOrMediaKitUrl", nonBlank(r.getPosterOrMediaKitUrl(), ""));
            m.put("releaseOrAuditionDate", r.getReleaseOrAuditionDate() != null ? r.getReleaseOrAuditionDate().toString() : "");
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
            boolean hasVideo = notBlank(r.getDraftUrl()) || notBlank(r.getLivePostUrl());
            m.put("contractExpiryDate", expiry != null ? expiry.toString() : "");
            m.put("contractExpired", expired);
            m.put("canDeleteVideo", expired && hasVideo);
            m.put("postReachViews", r.getPostReachViews() != null ? r.getPostReachViews() : 0L);
            m.put("revisionNotes", nonBlank(r.getRevisionNotes(), ""));
            m.put("paymentStatus", r.getPaymentStatus());
            m.put("razorpayOrderId", nonBlank(r.getRazorpayOrderId(), ""));
            m.put("razorpayPaymentId", nonBlank(r.getRazorpayPaymentId(), ""));
            m.put("boostRazorpayOrderId", nonBlank(r.getBoostRazorpayOrderId(), ""));
            m.put("boostRazorpayPaymentId", nonBlank(r.getBoostRazorpayPaymentId(), ""));
            m.put("isBoosted", r.isBoosted());
            m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
            m.put("updatedAt", r.getUpdatedAt() != null ? r.getUpdatedAt().toString() : "");
            return m;
        }).toList();
    }

    private Map<String, Object> toCampaignMap(PromotionCampaign c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("campaignCode", c.getCampaignCode());
        m.put("castingCompanyId", c.getCastingCompanyId());
        m.put("projectId", c.getProjectId());
        m.put("movieTitle", c.getMovieTitle());
        m.put("posterOrMediaKitUrl", nonBlank(c.getPosterOrMediaKitUrl(), ""));
        m.put("releaseOrAuditionDate", c.getReleaseOrAuditionDate() != null ? c.getReleaseOrAuditionDate().toString() : "");
        m.put("contractExpiryDate", c.getContractExpiryDate() != null ? c.getContractExpiryDate().toString() : "");
        m.put("deliverableType", c.getDeliverableType());
        m.put("targetLanguage", nonBlank(c.getTargetLanguage(), ""));
        m.put("targetRegion", nonBlank(c.getTargetRegion(), ""));
        m.put("offerType", c.getOfferType());
        m.put("budgetPerInfluencer", c.getBudgetPerInfluencer());
        m.put("guidelines", nonBlank(c.getGuidelines(), ""));
        m.put("talkingPoints", nonBlank(c.getTalkingPoints(), ""));
        m.put("mandatoryHashtags", nonBlank(c.getMandatoryHashtags(), ""));
        m.put("status", c.getStatus());
        m.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : "");
        return m;
    }

    public static String computeFollowerTier(long followers) {
        if (followers >= 1_000_000L) return "MEGA";
        if (followers >= 100_000L) return "MACRO";
        if (followers >= 10_000L) return "MICRO";
        return "NANO";
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean notBlank(String v) { return v != null && !v.isBlank(); }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fallback) { return notBlank(v) ? v : fallback; }
    private static String truncate(String v, int max) { return v == null || v.length() <= max ? v : v.substring(0, max); }
    private static Long parseLong(Object o) {
        try { return o == null || String.valueOf(o).isBlank() ? null : Long.valueOf(String.valueOf(o).trim()); }
        catch (NumberFormatException ex) { return null; }
    }
    private static BigDecimal parseBigDecimal(Object o) {
        if (o == null) return null;
        String raw = String.valueOf(o).trim().replace(",", "");
        if (raw.isBlank()) return null;
        try { return new BigDecimal(raw); }
        catch (NumberFormatException ex) { return null; }
    }
}
