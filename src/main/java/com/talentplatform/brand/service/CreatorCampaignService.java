package com.talentplatform.brand.service;

import com.example.demo.model.UserAccount;
import com.talentplatform.brand.model.*;
import com.talentplatform.brand.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CreatorCampaignService {

    private static final BigDecimal GST_RATE = new BigDecimal("0.18");

    private final CreatorBrandCampaignRepository campaignRepo;
    private final CreatorCampaignApplicationRepository appRepo;
    private final NegotiationMessageRepository msgRepo;
    private final CampaignSubmissionRepository subRepo;
    private final CampaignPayoutRepository payoutRepo;
    private final BrandProfileRepository brandProfileRepo;
    private final ObjectMapper objectMapper;

    public CreatorCampaignService(
            CreatorBrandCampaignRepository campaignRepo,
            CreatorCampaignApplicationRepository appRepo,
            NegotiationMessageRepository msgRepo,
            CampaignSubmissionRepository subRepo,
            CampaignPayoutRepository payoutRepo,
            BrandProfileRepository brandProfileRepo,
            ObjectMapper objectMapper
    ) {
        this.campaignRepo = campaignRepo;
        this.appRepo = appRepo;
        this.msgRepo = msgRepo;
        this.subRepo = subRepo;
        this.payoutRepo = payoutRepo;
        this.brandProfileRepo = brandProfileRepo;
        this.objectMapper = objectMapper;
    }

    public Map<String, Object> getCreatorSummary(UserAccount creator) {
        long openCampaigns = campaignRepo.countByStatus("OPEN");
        List<CreatorCampaignApplication> apps = appRepo.findByCreatorIdOrderByUpdatedAtDesc(creator.getId());
        long appliedAndInReview = apps.stream()
                .filter(a -> Set.of("APPLIED", "SHORTLISTED", "NEGOTIATING").contains(upper(a.getStatus())))
                .count();
        long activeCollaborations = apps.stream()
                .filter(a -> "ACCEPTED".equals(upper(a.getStatus())))
                .count();
        BigDecimal totalEarned = payoutRepo.findByCreatorIdOrderByIdDesc(creator.getId()).stream()
                .filter(p -> "PAID".equals(upper(p.getPaymentStatus())))
                .map(CampaignPayout::getNetPayoutAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("openCampaigns", openCampaigns);
        out.put("appliedAndInReview", appliedAndInReview);
        out.put("activeCollaborations", activeCollaborations);
        out.put("totalEarned", totalEarned);
        return out;
    }

    public List<Map<String, Object>> discoverCampaigns(
            UserAccount creator,
            String q,
            String category,
            String executionMode,
            String compensationType,
            String sort
    ) {
        List<CreatorBrandCampaign> openList = campaignRepo.findByStatusOrderByCreatedAtDesc("OPEN");
        Set<Long> appliedCampaignIds = new HashSet<>();
        appRepo.findByCreatorIdOrderByUpdatedAtDesc(creator.getId())
                .forEach(a -> appliedCampaignIds.add(a.getCampaignId()));

        String qLow = q != null ? q.trim().toLowerCase(Locale.ROOT) : "";
        String catFilter = category != null ? category.trim().toUpperCase(Locale.ROOT) : "";
        String modeFilter = executionMode != null ? executionMode.trim().toUpperCase(Locale.ROOT) : "";
        String compFilter = compensationType != null ? compensationType.trim().toUpperCase(Locale.ROOT) : "";

        List<CreatorBrandCampaign> filtered = new ArrayList<>(openList.stream().filter(c -> {
            if (!qLow.isEmpty()) {
                String hay = (str(c.getTitle()) + " " + str(c.getDescription()) + " " + str(c.getBrandName()) + " " + str(c.getLocationCity()) + " " + str(c.getCategory())).toLowerCase(Locale.ROOT);
                if (!hay.contains(qLow)) return false;
            }
            if (!catFilter.isEmpty() && !"ALL".equals(catFilter) && !upper(c.getCategory()).equals(catFilter)) return false;
            if (!modeFilter.isEmpty() && !"ALL".equals(modeFilter) && !upper(c.getExecutionMode()).equals(modeFilter)) return false;
            if (!compFilter.isEmpty() && !"ALL".equals(compFilter) && !upper(c.getCompensationType()).equals(compFilter)) return false;
            return true;
        }).toList());

        if ("BUDGET_DESC".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(CreatorBrandCampaign::getBudgetAmount).reversed());
        } else if ("BUDGET_ASC".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(CreatorBrandCampaign::getBudgetAmount));
        } else if ("DEADLINE".equalsIgnoreCase(sort)) {
            filtered.sort(Comparator.comparing(c -> c.getDeadline() != null ? c.getDeadline() : LocalDateTime.MAX));
        }

        return filtered.stream().map(c -> {
            Map<String, Object> m = toCampaignMap(c, false);
            m.put("hasApplied", appliedCampaignIds.contains(c.getId()));
            return m;
        }).toList();
    }

    public Map<String, Object> getCampaignBrief(UserAccount creator, Long campaignId) {
        CreatorBrandCampaign c = campaignRepo.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        Optional<CreatorCampaignApplication> appOpt = appRepo.findByCampaignIdAndCreatorId(campaignId, creator.getId());
        boolean isAccepted = appOpt.map(a -> "ACCEPTED".equals(upper(a.getStatus()))).orElse(false);
        Map<String, Object> m = toCampaignMap(c, isAccepted);
        m.put("hasApplied", appOpt.isPresent());
        m.put("applicationStatus", appOpt.map(CreatorCampaignApplication::getStatus).orElse(null));
        return m;
    }

    @Transactional
    public Map<String, Object> applyToCampaign(UserAccount creator, Long campaignId, Map<String, Object> body) {
        CreatorBrandCampaign campaign = campaignRepo.findById(campaignId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (!"OPEN".equals(upper(campaign.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campaign is no longer accepting applications.");
        }
        if (appRepo.existsByCampaignIdAndCreatorId(campaignId, creator.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this campaign.");
        }

        BigDecimal rate = parseDecimal(body.get("proposedRate"), campaign.getBudgetAmount());
        if (rate.compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Proposed rate cannot be negative.");
        }
        boolean gstApplicable = Boolean.TRUE.equals(body.get("gstApplicable"));
        BigDecimal gstAmount = gstApplicable ? rate.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalPayable = rate.add(gstAmount).setScale(2, RoundingMode.HALF_UP);

        CreatorCampaignApplication app = new CreatorCampaignApplication();
        app.setCampaignId(campaignId);
        app.setCreatorId(creator.getId());
        app.setCreatorName(creator.getFullName() != null ? creator.getFullName() : creator.getEmail());
        app.setPitchMessage(str(body.get("pitchMessage")).trim());
        app.setProposedRate(rate);
        app.setGstApplicable(gstApplicable);
        app.setGstAmount(gstAmount);
        app.setTotalPayable(totalPayable);
        app.setPortfolioLinksJson(toJson(body.get("portfolioLinks") instanceof List<?> ? body.get("portfolioLinks") : List.of()));
        app.setStatus("APPLIED");
        CreatorCampaignApplication saved = appRepo.save(app);

        return toApplicationMap(saved, campaign);
    }

    public List<Map<String, Object>> listCreatorApplications(UserAccount creator) {
        List<CreatorCampaignApplication> apps = appRepo.findByCreatorIdOrderByUpdatedAtDesc(creator.getId());
        return apps.stream().map(a -> {
            CreatorBrandCampaign c = campaignRepo.findById(a.getCampaignId()).orElse(null);
            return toApplicationMap(a, c);
        }).toList();
    }

    public List<Map<String, Object>> listApplicationMessages(UserAccount user, Long applicationId, boolean isBrand) {
        CreatorCampaignApplication app = appRepo.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        verifyApplicationAccess(app, user, isBrand);
        return msgRepo.findByApplicationIdOrderByCreatedAtAsc(applicationId).stream().map(this::toMessageMap).toList();
    }

    @Transactional
    public Map<String, Object> postApplicationMessage(UserAccount creator, Long applicationId, Map<String, Object> body) {
        CreatorCampaignApplication app = appRepo.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getCreatorId(), creator.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your application.");
        }

        String action = upper(str(body.get("action")));
        if ("ACCEPT_OFFER".equals(action)) {
            List<NegotiationMessage> msgs = msgRepo.findByApplicationIdOrderByCreatedAtAsc(applicationId);
            NegotiationMessage pendingOffer = null;
            for (int i = msgs.size() - 1; i >= 0; i--) {
                if ("PENDING".equals(upper(msgs.get(i).getOfferStatus())) && msgs.get(i).getCounterOfferAmount() != null) {
                    pendingOffer = msgs.get(i);
                    break;
                }
            }
            if (pendingOffer == null) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No pending counter-offer to accept.");
            }
            pendingOffer.setOfferStatus("ACCEPTED");
            msgRepo.save(pendingOffer);

            BigDecimal newRate = pendingOffer.getCounterOfferAmount();
            BigDecimal gstAmt = app.isGstApplicable() ? newRate.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
            app.setProposedRate(newRate);
            app.setGstAmount(gstAmt);
            app.setTotalPayable(newRate.add(gstAmt).setScale(2, RoundingMode.HALF_UP));
            app.setStatus("ACCEPTED");
            appRepo.save(app);

            NegotiationMessage reply = new NegotiationMessage();
            reply.setApplicationId(applicationId);
            reply.setSenderRole("CREATOR");
            reply.setSenderId(creator.getId());
            reply.setMessageText("Accepted counter-offer of ₹" + newRate.toPlainString());
            reply.setOfferStatus("ACCEPTED");
            msgRepo.save(reply);
        } else {
            String msgText = str(body.get("messageText")).trim();
            if (msgText.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Message text is required.");
            }
            NegotiationMessage msg = new NegotiationMessage();
            msg.setApplicationId(applicationId);
            msg.setSenderRole("CREATOR");
            msg.setSenderId(creator.getId());
            msg.setMessageText(msgText);
            if (body.get("counterOfferAmount") != null && !str(body.get("counterOfferAmount")).isBlank()) {
                msg.setCounterOfferAmount(parseDecimal(body.get("counterOfferAmount"), BigDecimal.ZERO));
                msg.setOfferStatus("PENDING");
                if (!"ACCEPTED".equals(upper(app.getStatus()))) {
                    app.setStatus("NEGOTIATING");
                    appRepo.save(app);
                }
            } else {
                msg.setOfferStatus("NONE");
            }
            msgRepo.save(msg);
        }

        CreatorBrandCampaign camp = campaignRepo.findById(app.getCampaignId()).orElse(null);
        return toApplicationMap(app, camp);
    }

    @Transactional
    public Map<String, Object> signAgreement(UserAccount creator, Long applicationId) {
        CreatorCampaignApplication app = appRepo.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getCreatorId(), creator.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your application.");
        }
        if (!"ACCEPTED".equals(upper(app.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agreement can only be signed after acceptance.");
        }
        if (app.getAgreementSignedAt() == null) {
            app.setAgreementSignedAt(LocalDateTime.now());
            appRepo.save(app);
        }
        CreatorBrandCampaign camp = campaignRepo.findById(app.getCampaignId()).orElse(null);
        return toApplicationMap(app, camp);
    }

    @Transactional
    public Map<String, Object> submitDraft(UserAccount creator, Long applicationId, Map<String, Object> body) {
        CreatorCampaignApplication app = appRepo.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Objects.equals(app.getCreatorId(), creator.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your application.");
        }
        if (!"ACCEPTED".equals(upper(app.getStatus()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Campaign application must be ACCEPTED before submitting.");
        }
        if (app.getAgreementSignedAt() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please sign the digital agreement before uploading a draft.");
        }

        String draftUrl = str(body.get("draftMediaUrl")).trim();
        if (draftUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Draft media URL is required.");
        }
        String captionText = str(body.get("captionText")).trim();

        CampaignSubmission sub = subRepo.findTopByApplicationIdOrderByIdDesc(applicationId).orElseGet(CampaignSubmission::new);
        boolean isResubmit = sub.getId() != null && "CHANGES_REQUESTED".equals(upper(sub.getReviewStatus()));
        sub.setApplicationId(applicationId);
        sub.setCampaignId(app.getCampaignId());
        sub.setCreatorId(creator.getId());
        sub.setDraftMediaUrl(draftUrl);
        sub.setCaptionText(captionText);
        sub.setReviewStatus("PENDING_REVIEW");
        if (isResubmit) {
            sub.setRevisionCount(sub.getRevisionCount() + 1);
        }
        sub.setSubmittedAt(LocalDateTime.now());
        CampaignSubmission saved = subRepo.save(sub);
        return toSubmissionMap(saved);
    }

    @Transactional
    public Map<String, Object> submitLiveLink(UserAccount creator, Long submissionId, Map<String, Object> body) {
        CampaignSubmission sub = subRepo.findById(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found."));
        if (!Objects.equals(sub.getCreatorId(), creator.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your submission.");
        }
        if (!"APPROVED".equals(upper(sub.getReviewStatus()))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Live post URL can only be submitted once the draft is APPROVED.");
        }
        String livePostUrl = str(body.get("livePostUrl")).trim();
        if (livePostUrl.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Live post URL is required.");
        }
        sub.setLivePostUrl(livePostUrl);
        subRepo.save(sub);

        CreatorCampaignApplication app = appRepo.findById(sub.getApplicationId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        CreatorBrandCampaign camp = campaignRepo.findById(sub.getCampaignId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));

        CampaignPayout payout = payoutRepo.findByApplicationId(app.getId()).orElseGet(() -> {
            CampaignPayout p = new CampaignPayout();
            p.setApplicationId(app.getId());
            p.setCreatorId(creator.getId());
            p.setBrandId(camp.getBrandId());
            p.setBaseAmount(app.getProposedRate());
            p.setGstAmount(app.getGstAmount());
            p.setNetPayoutAmount(app.getTotalPayable());
            p.setPaymentStatus("PENDING");
            p.setInvoiceNumber("INV-CC-" + app.getId() + "-" + System.currentTimeMillis() % 100000);
            return p;
        });
        CampaignPayout savedPayout = payoutRepo.save(payout);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("submission", toSubmissionMap(sub));
        out.put("payout", toPayoutMap(savedPayout, camp, sub));
        return out;
    }

    public List<Map<String, Object>> listCreatorPayouts(UserAccount creator) {
        return payoutRepo.findByCreatorIdOrderByIdDesc(creator.getId()).stream().map(p -> {
            CreatorCampaignApplication app = appRepo.findById(p.getApplicationId()).orElse(null);
            CreatorBrandCampaign camp = app != null ? campaignRepo.findById(app.getCampaignId()).orElse(null) : null;
            CampaignSubmission sub = app != null ? subRepo.findTopByApplicationIdOrderByIdDesc(app.getId()).orElse(null) : null;
            return toPayoutMap(p, camp, sub);
        }).toList();
    }

    // --- Brand Sync Endpoints ---

    public Map<String, Object> getBrandCampaignWorkspace(Long brandId) {
        List<CreatorBrandCampaign> campaigns = campaignRepo.findByBrandIdOrderByCreatedAtDesc(brandId);
        List<Long> campIds = campaigns.stream().map(CreatorBrandCampaign::getId).toList();
        List<CreatorCampaignApplication> apps = campIds.isEmpty() ? List.of() : appRepo.findByCampaignIdInOrderByCreatedAtDesc(campIds);
        List<CampaignSubmission> subs = campIds.isEmpty() ? List.of() : subRepo.findByCampaignIdInOrderBySubmittedAtDesc(campIds);
        List<CampaignPayout> payouts = payoutRepo.findByBrandIdOrderByIdDesc(brandId);

        Map<Long, CreatorBrandCampaign> campMap = new HashMap<>();
        campaigns.forEach(c -> campMap.put(c.getId(), c));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("campaigns", campaigns.stream().map(c -> toCampaignMap(c, true)).toList());
        out.put("applications", apps.stream().map(a -> toApplicationMap(a, campMap.get(a.getCampaignId()))).toList());
        out.put("submissions", subs.stream().map(this::toSubmissionMap).toList());
        out.put("payouts", payouts.stream().map(p -> toPayoutMap(p, null, null)).toList());
        return out;
    }

    @Transactional
    public Map<String, Object> updateApplicationStatusByBrand(Long brandId, Long applicationId, Map<String, Object> body) {
        CreatorCampaignApplication app = appRepo.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        CreatorBrandCampaign camp = campaignRepo.findById(app.getCampaignId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (!Objects.equals(camp.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your campaign.");
        }

        String status = upper(str(body.get("status")));
        if (!Set.of("APPLIED", "SHORTLISTED", "NEGOTIATING", "ACCEPTED", "REJECTED").contains(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid application status.");
        }
        app.setStatus(status);
        if (body.containsKey("brandFeedbackNote")) {
            app.setBrandFeedbackNote(str(body.get("brandFeedbackNote")).trim());
        }

        if (body.get("counterOfferAmount") != null && !str(body.get("counterOfferAmount")).isBlank()) {
            BigDecimal counter = parseDecimal(body.get("counterOfferAmount"), app.getProposedRate());
            NegotiationMessage msg = new NegotiationMessage();
            msg.setApplicationId(applicationId);
            msg.setSenderRole("BRAND");
            msg.setSenderId(brandId);
            String note = str(body.get("brandFeedbackNote")).trim();
            msg.setMessageText(note.isEmpty() ? ("Counter-offer of ₹" + counter.toPlainString()) : note);
            msg.setCounterOfferAmount(counter);
            msg.setOfferStatus("PENDING");
            msgRepo.save(msg);
        }
        CreatorCampaignApplication saved = appRepo.save(app);
        return toApplicationMap(saved, camp);
    }

    @Transactional
    public Map<String, Object> reviewSubmissionByBrand(Long brandId, Long submissionId, Map<String, Object> body) {
        CampaignSubmission sub = subRepo.findById(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found."));
        CreatorBrandCampaign camp = campaignRepo.findById(sub.getCampaignId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Campaign not found."));
        if (!Objects.equals(camp.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your campaign.");
        }

        String reviewStatus = upper(str(body.get("reviewStatus")));
        if (!Set.of("APPROVED", "CHANGES_REQUESTED").contains(reviewStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "reviewStatus must be APPROVED or CHANGES_REQUESTED.");
        }
        sub.setReviewStatus(reviewStatus);
        if (body.containsKey("revisionNotes")) {
            sub.setRevisionNotes(str(body.get("revisionNotes")).trim());
        }
        if ("APPROVED".equals(reviewStatus)) {
            sub.setApprovedAt(LocalDateTime.now());
        }
        return toSubmissionMap(subRepo.save(sub));
    }

    @Transactional
    public Map<String, Object> markPayoutPaidByBrand(Long brandId, Long payoutId, Map<String, Object> body) {
        CampaignPayout payout = payoutRepo.findById(payoutId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payout not found."));
        if (!Objects.equals(payout.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your payout.");
        }
        payout.setPaymentStatus("PAID");
        payout.setTransactionRefId(str(body.getOrDefault("transactionRefId", "TXN-" + System.currentTimeMillis())));
        payout.setPaidAt(LocalDateTime.now());
        return toPayoutMap(payoutRepo.save(payout), null, null);
    }

    private void verifyApplicationAccess(CreatorCampaignApplication app, UserAccount user, boolean isBrand) {
        if (!isBrand && !Objects.equals(app.getCreatorId(), user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
    }

    private Map<String, Object> toCampaignMap(CreatorBrandCampaign c, boolean includePrivateAddress) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("brandId", c.getBrandId());
        String bName = c.getBrandName();
        if (bName == null || bName.isBlank()) {
            bName = brandProfileRepo.findById(c.getBrandId()).map(BrandProfile::getBrandName).orElse("Brand Partner");
        }
        m.put("brandName", bName);
        m.put("title", c.getTitle());
        m.put("description", c.getDescription());
        m.put("category", c.getCategory());
        m.put("coverImageUrl", c.getCoverImageUrl());
        m.put("executionMode", c.getExecutionMode());
        m.put("locationCity", c.getLocationCity());
        if (includePrivateAddress) {
            m.put("exactVenueAddress", c.getExactVenueAddress());
        }
        m.put("deliverables", fromJsonList(c.getDeliverablesJson()));
        m.put("guidelines", fromJsonMap(c.getGuidelinesJson()));
        m.put("compensationType", c.getCompensationType());
        m.put("budgetAmount", c.getBudgetAmount());
        m.put("isNegotiable", c.isNegotiable());
        m.put("deadline", c.getDeadline() != null ? c.getDeadline().toString() : null);
        m.put("status", c.getStatus());
        m.put("createdAt", c.getCreatedAt() != null ? c.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toApplicationMap(CreatorCampaignApplication a, CreatorBrandCampaign c) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("campaignId", a.getCampaignId());
        m.put("creatorId", a.getCreatorId());
        m.put("creatorName", a.getCreatorName());
        m.put("pitchMessage", a.getPitchMessage());
        m.put("proposedRate", a.getProposedRate());
        m.put("gstApplicable", a.isGstApplicable());
        m.put("gstAmount", a.getGstAmount());
        m.put("totalPayable", a.getTotalPayable());
        m.put("portfolioLinks", fromJsonList(a.getPortfolioLinksJson()));
        m.put("status", a.getStatus());
        m.put("brandFeedbackNote", a.getBrandFeedbackNote());
        m.put("agreementSignedAt", a.getAgreementSignedAt() != null ? a.getAgreementSignedAt().toString() : null);
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
        m.put("updatedAt", a.getUpdatedAt() != null ? a.getUpdatedAt().toString() : null);
        if (c != null) {
            boolean isAccepted = "ACCEPTED".equals(upper(a.getStatus()));
            m.put("campaign", toCampaignMap(c, isAccepted));
        }
        m.put("messages", msgRepo.findByApplicationIdOrderByCreatedAtAsc(a.getId()).stream().map(this::toMessageMap).toList());
        subRepo.findTopByApplicationIdOrderByIdDesc(a.getId()).ifPresent(s -> m.put("latestSubmission", toSubmissionMap(s)));
        payoutRepo.findByApplicationId(a.getId()).ifPresent(p -> m.put("payout", toPayoutMap(p, c, null)));
        return m;
    }

    private Map<String, Object> toMessageMap(NegotiationMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("applicationId", msg.getApplicationId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderId", msg.getSenderId());
        m.put("messageText", msg.getMessageText());
        m.put("counterOfferAmount", msg.getCounterOfferAmount());
        m.put("offerStatus", msg.getOfferStatus());
        m.put("createdAt", msg.getCreatedAt() != null ? msg.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toSubmissionMap(CampaignSubmission s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("applicationId", s.getApplicationId());
        m.put("campaignId", s.getCampaignId());
        m.put("creatorId", s.getCreatorId());
        m.put("draftMediaUrl", s.getDraftMediaUrl());
        m.put("captionText", s.getCaptionText());
        m.put("reviewStatus", s.getReviewStatus());
        m.put("revisionNotes", s.getRevisionNotes());
        m.put("revisionCount", s.getRevisionCount());
        m.put("livePostUrl", s.getLivePostUrl());
        m.put("submittedAt", s.getSubmittedAt() != null ? s.getSubmittedAt().toString() : null);
        m.put("approvedAt", s.getApprovedAt() != null ? s.getApprovedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toPayoutMap(CampaignPayout p, CreatorBrandCampaign c, CampaignSubmission s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("applicationId", p.getApplicationId());
        m.put("creatorId", p.getCreatorId());
        m.put("brandId", p.getBrandId());
        m.put("baseAmount", p.getBaseAmount());
        m.put("gstAmount", p.getGstAmount());
        m.put("netPayoutAmount", p.getNetPayoutAmount());
        m.put("paymentStatus", p.getPaymentStatus());
        m.put("transactionRefId", p.getTransactionRefId());
        m.put("invoiceNumber", p.getInvoiceNumber());
        m.put("paidAt", p.getPaidAt() != null ? p.getPaidAt().toString() : null);
        if (c != null) {
            m.put("campaignTitle", c.getTitle());
            m.put("brandName", c.getBrandName());
        }
        if (s != null) {
            m.put("livePostUrl", s.getLivePostUrl());
        }
        return m;
    }

    private List<String> fromJsonList(String raw) {
        if (raw == null || raw.isBlank()) return List.of();
        try {
            return objectMapper.readValue(raw, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private Map<String, Object> fromJsonMap(String raw) {
        if (raw == null || raw.isBlank()) return Map.of();
        try {
            return objectMapper.readValue(raw, new TypeReference<Map<String, Object>>() {});
        } catch (Exception e) {
            return Map.of();
        }
    }

    private String toJson(Object obj) {
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            return "[]";
        }
    }

    private static BigDecimal parseDecimal(Object raw, BigDecimal fallback) {
        if (raw == null) return fallback != null ? fallback : BigDecimal.ZERO;
        try {
            return new BigDecimal(String.valueOf(raw).trim());
        } catch (Exception e) {
            return fallback != null ? fallback : BigDecimal.ZERO;
        }
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static String upper(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }
}
