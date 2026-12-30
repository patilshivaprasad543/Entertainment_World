package com.talentplatform.brand.bph.service;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.ProductionProject;
import com.example.demo.repository.ProductionProjectRepository;
import com.talentplatform.brand.bph.model.*;
import com.talentplatform.brand.bph.repository.*;
import com.talentplatform.brand.model.BrandProfile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class SponsorshipWorkflowService {

    private static final BigDecimal GST_RATE = new BigDecimal("0.18");

    private final ProductionProjectRepository projectRepo;
    private final ProjectSponsorshipOfferRepository offerRepo;
    private final SponsorshipBriefRepository briefRepo;
    private final SponsorshipPitchRepository pitchRepo;
    private final SponsorshipDealRepository dealRepo;
    private final SponsorshipPaymentRepository paymentRepo;

    public SponsorshipWorkflowService(
            ProductionProjectRepository projectRepo,
            ProjectSponsorshipOfferRepository offerRepo,
            SponsorshipBriefRepository briefRepo,
            SponsorshipPitchRepository pitchRepo,
            SponsorshipDealRepository dealRepo,
            SponsorshipPaymentRepository paymentRepo
    ) {
        this.projectRepo = projectRepo;
        this.offerRepo = offerRepo;
        this.briefRepo = briefRepo;
        this.pitchRepo = pitchRepo;
        this.dealRepo = dealRepo;
        this.paymentRepo = paymentRepo;
    }

    // ==================== 1. DISCOVERY & AUTO-MATCH ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOpportunities(
            BrandProfile brand,
            String format,
            String genre,
            String language,
            String releaseWindow,
            BigDecimal maxBudget
    ) {
        Long bid = brand.getId();
        List<SponsorshipDeal> myDeals = dealRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(bid);
        Map<Long, SponsorshipDeal> dealByProject = new HashMap<>();
        for (SponsorshipDeal d : myDeals) {
            if (d.getProjectId() != null) dealByProject.putIfAbsent(d.getProjectId(), d);
        }

        List<SponsorshipBrief> myBriefs = briefRepo.findByBrandIdOrderByCreatedAtDescIdDesc(bid);
        Set<String> brandLangs = new HashSet<>();
        Set<String> brandAudiences = new HashSet<>();
        BigDecimal brandBudgetCap = null;
        for (SponsorshipBrief b : myBriefs) {
            if (b.getTargetLanguages() != null) {
                for (String s : b.getTargetLanguages().split(",")) {
                    if (!s.isBlank()) brandLangs.add(s.trim().toLowerCase());
                }
            }
            if (b.getTargetAudience() != null && !b.getTargetAudience().isBlank()) {
                brandAudiences.add(b.getTargetAudience().trim().toLowerCase());
            }
            if (b.getBudgetMax() != null && b.getBudgetMax().compareTo(BigDecimal.ZERO) > 0) {
                if (brandBudgetCap == null || b.getBudgetMax().compareTo(brandBudgetCap) > 0) {
                    brandBudgetCap = b.getBudgetMax();
                }
            }
        }

        String industry = nonBlank(brand.getIndustryCategory(), "").toLowerCase();
        String about = nonBlank(brand.getAboutCompany(), "").toLowerCase();

        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductionProject p : projectRepo.findAll()) {
            if (!p.isOpenForBrandSponsorship()) continue;

            if (isFilterSet(format) && !containsIgnoreCase(p.getProjectType(), format)) continue;
            if (isFilterSet(genre) && !containsIgnoreCase(p.getGenre(), genre)) continue;
            if (isFilterSet(language) && !containsIgnoreCase(p.getProjectLanguage(), language)) continue;
            if (isFilterSet(releaseWindow) && !containsIgnoreCase(p.getExpectedTimeline(), releaseWindow)) continue;
            if (maxBudget != null && maxBudget.compareTo(BigDecimal.ZERO) > 0
                    && p.getSponsorshipTargetBudget() != null
                    && p.getSponsorshipTargetBudget().compareTo(maxBudget) > 0) continue;

            // Compute auto-match score (0-100)
            int score = 40;
            List<String> reasons = new ArrayList<>();

            String projText = (nonBlank(p.getGenre(), "") + " " + nonBlank(p.getProjectType(), "") + " "
                    + nonBlank(p.getLogline(), "") + " " + nonBlank(p.getProductPlacementOpportunity(), "")).toLowerCase();

            if (!industry.isBlank() && (projText.contains(industry) || industryMatchesGenre(industry, projText))) {
                score += 25;
                reasons.add("Matches your " + brand.getIndustryCategory() + " category");
            } else if (!about.isBlank() && anyKeywordOverlap(about, projText)) {
                score += 20;
                reasons.add("Strong brand story & audience fit");
            } else if (p.getProductPlacementOpportunity() != null && !p.getProductPlacementOpportunity().isBlank()) {
                score += 15;
                reasons.add("Active in-scene product placement slot");
            }

            if (p.getProjectLanguage() != null) {
                String pLang = p.getProjectLanguage().trim().toLowerCase();
                if (!brandLangs.isEmpty() && brandLangs.stream().anyMatch(pLang::contains)) {
                    score += 20;
                    reasons.add("Matches your target language: " + p.getProjectLanguage());
                } else if (pLang.contains("hindi") || pLang.contains("english") || pLang.contains("pan")) {
                    score += 10;
                    reasons.add("Wide " + p.getProjectLanguage() + " audience reach");
                }
            }

            if (!brandAudiences.isEmpty() && brandAudiences.stream().anyMatch(projText::contains)) {
                score += 15;
                reasons.add("Matches your target audience");
            }

            if (brandBudgetCap != null && p.getSponsorshipTargetBudget() != null
                    && p.getSponsorshipTargetBudget().compareTo(brandBudgetCap) <= 0) {
                score += 15;
                reasons.add("Within your sponsorship budget");
            } else if (p.getSponsorshipTargetBudget() != null && p.getSponsorshipTargetBudget().compareTo(BigDecimal.ZERO) > 0) {
                score += 10;
            }

            score = Math.min(100, score);
            if (reasons.isEmpty()) reasons.add("Open verified studio sponsorship");

            ProductionHouse ph = p.getProductionHouse();
            boolean verified = ph != null && "APPROVED".equalsIgnoreCase(String.valueOf(ph.getVerificationStatus()));

            List<String> tiers = new ArrayList<>();
            if (p.getSponsorshipTier() != null && !p.getSponsorshipTier().isBlank()) tiers.add(p.getSponsorshipTier());
            for (String t : List.of("Title Sponsor", "In-Scene Placement", "Barter")) {
                if (tiers.stream().noneMatch(x -> x.equalsIgnoreCase(t))) tiers.add(t);
            }

            Map<String, Object> dto = new LinkedHashMap<>();
            dto.put("id", p.getId());
            dto.put("projectTitle", p.getProjectTitle());
            dto.put("projectType", nonBlank(p.getProjectType(), "Feature Film"));
            dto.put("genre", nonBlank(p.getGenre(), "Drama"));
            dto.put("projectLanguage", nonBlank(p.getProjectLanguage(), "Hindi"));
            dto.put("productionStage", nonBlank(p.getProductionStage(), "Pre-production"));
            dto.put("expectedTimeline", nonBlank(p.getExpectedTimeline(), "TBD"));
            dto.put("ottDistribution", nonBlank(p.getProposedTerms(), "Theatrical + OTT Rights Open"));
            dto.put("logline", p.getLogline());
            dto.put("posterUrl", p.getPosterUrl());
            dto.put("productionHouseId", ph != null ? ph.getId() : null);
            dto.put("productionHouseName", ph != null ? nonBlank(ph.getCompanyName(), "Production House") : "Production House");
            dto.put("verified", verified);
            dto.put("availableTiers", tiers);
            dto.put("sponsorshipTier", tiers.get(0));
            dto.put("minBudget", p.getSponsorshipTargetBudget() != null ? p.getSponsorshipTargetBudget() : BigDecimal.ZERO);
            dto.put("sponsorshipTargetBudget", p.getSponsorshipTargetBudget() != null ? p.getSponsorshipTargetBudget() : BigDecimal.ZERO);
            dto.put("productPlacementOpportunity", p.getProductPlacementOpportunity());
            dto.put("matchScore", score);
            dto.put("matched", score >= 70);
            dto.put("matchReasons", reasons);

            SponsorshipDeal existing = dealByProject.get(p.getId());
            dto.put("dealId", existing != null ? existing.getId() : null);
            dto.put("dealStatus", existing != null ? existing.getStatus() : "NONE");
            out.add(dto);
        }

        out.sort((a, b) -> Integer.compare((Integer) b.get("matchScore"), (Integer) a.get("matchScore")));
        return out;
    }

    // ==================== 2. SPONSOR PROJECT REQUEST ====================

    @Transactional
    public Map<String, Object> createSponsorshipRequest(BrandProfile brand, Map<String, Object> body) {
        Long projectId = parseLong(body.get("projectId"));
        if (projectId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project ID is required.");
        }
        ProductionProject p = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));
        ProductionHouse ph = p.getProductionHouse();
        if (ph == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Project has no linked production house.");
        }

        String dealType = normalizeDealType(str(body.get("dealType")));
        BigDecimal baseAmt = "BARTER".equals(dealType) ? BigDecimal.ZERO : nz(parseDecimal(body.get("proposedBudget")));
        String tier = nonBlank(str(body.get("sponsorshipTier")), nonBlank(p.getSponsorshipTier(), "In-Scene Placement"));
        String productDetails = str(body.get("productDetails"));
        String integrationNotes = str(body.get("integrationNotes"));

        // Mirror into ProjectSponsorshipOffer so Production House Brand Promotions inbox shows it immediately
        ProjectSponsorshipOffer offer = new ProjectSponsorshipOffer();
        offer.setProjectId(p.getId());
        offer.setProjectTitle(p.getProjectTitle());
        offer.setProductionHouseId(ph.getId());
        offer.setProductionHouseName(ph.getCompanyName());
        offer.setBrandId(brand.getId());
        offer.setBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        offer.setSponsorshipTier(tier);
        offer.setOfferedAmount(baseAmt);
        offer.setPromotionBrief(nonBlank(integrationNotes, productDetails));
        offer.setInitiatedBy("BRAND");
        offer.setStatus("PENDING");
        offer = offerRepo.save(offer);

        SponsorshipDeal deal = new SponsorshipDeal();
        deal.setBrandId(brand.getId());
        deal.setBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        deal.setProductionHouseId(ph.getId());
        deal.setProductionHouseName(nonBlank(ph.getCompanyName(), "Production House"));
        deal.setProjectId(p.getId());
        deal.setProjectTitle(p.getProjectTitle());
        deal.setSourceOfferId(offer.getId());
        deal.setSourceType("BRAND_REQUEST");
        deal.setSponsorshipTier(tier);
        deal.setDealType(dealType);
        applyAmounts(deal, baseAmt);
        deal.setProductDetails(productDetails);
        deal.setIntegrationNotes(integrationNotes);
        String adVidUrl = normalizeUrl(str(body.get("brandAdVideoUrl")));
        String posterUrl = normalizeUrl(str(body.get("brandPosterUrl")));
        String guidelines = str(body.get("brandPromoGuidelines"));
        if (!adVidUrl.isEmpty() || !posterUrl.isEmpty() || !guidelines.isEmpty()) {
            deal.setBrandAdVideoUrl(adVidUrl.isEmpty() ? null : adVidUrl);
            deal.setBrandPosterUrl(posterUrl.isEmpty() ? null : posterUrl);
            deal.setBrandPromoGuidelines(guidelines.isEmpty() ? null : guidelines);
            deal.setBrandAssetsUpdatedAt(LocalDateTime.now());
        }
        deal.setReleaseWindow(nonBlank(p.getExpectedTimeline(), "TBD"));
        deal.setStatus("REQUEST_SENT");
        deal.setDealMemoText(generateDealMemo(deal));
        deal = dealRepo.save(deal);

        return toDealDto(deal);
    }

    // ==================== 3. BRIEFS & PITCHES (REVERSE MARKETPLACE) ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBrandBriefs(Long brandId) {
        return briefRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brandId).stream().map(b -> {
            Map<String, Object> m = toBriefDto(b);
            List<SponsorshipPitch> pitches = pitchRepo.findByBriefIdOrderByCreatedAtDescIdDesc(b.getId());
            m.put("pitchCount", pitches.size());
            m.put("pitches", pitches.stream().map(this::toPitchDto).toList());
            return m;
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listOpenBriefsForPh() {
        return briefRepo.findByStatusOrderByCreatedAtDescIdDesc("OPEN").stream().map(b -> {
            Map<String, Object> m = toBriefDto(b);
            m.put("pitchCount", pitchRepo.countByBriefId(b.getId()));
            return m;
        }).toList();
    }

    @Transactional
    public Map<String, Object> createBrief(BrandProfile brand, Map<String, Object> body) {
        String title = str(body.get("title"));
        String productName = str(body.get("productName"));
        if (title.isBlank() || productName.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brief title and product name are required.");
        }
        SponsorshipBrief b = new SponsorshipBrief();
        b.setBrandId(brand.getId());
        b.setBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        b.setTitle(title);
        b.setProductName(productName);
        Object formatsObj = body.get("targetFormats");
        if (formatsObj instanceof Collection<?> col) {
            b.setTargetFormats(String.join(", ", col.stream().map(String::valueOf).toList()));
        } else {
            b.setTargetFormats(str(formatsObj));
        }
        b.setIntegrationType(nonBlank(str(body.get("integrationType")), "Hero Product Usage"));
        b.setTargetAudience(str(body.get("targetAudience")));
        b.setTargetLanguages(str(body.get("targetLanguages")));
        b.setReleaseFrom(parseDate(body.get("releaseFrom")));
        b.setReleaseTo(parseDate(body.get("releaseTo")));
        b.setBudgetMin(nz(parseDecimal(body.get("budgetMin"))));
        b.setBudgetMax(nz(parseDecimal(body.get("budgetMax"))));
        b.setDealType(normalizeDealType(str(body.get("dealType"))));
        b.setDescription(str(body.get("description")));
        b.setProductShippingRequired(Boolean.parseBoolean(String.valueOf(body.getOrDefault("productShippingRequired", false))));
        b.setStatus("OPEN");
        b = briefRepo.save(b);
        Map<String, Object> dto = toBriefDto(b);
        dto.put("pitchCount", 0);
        dto.put("pitches", List.of());
        return dto;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPitchesForBrief(Long brandId, Long briefId) {
        SponsorshipBrief b = briefRepo.findById(briefId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brief not found."));
        if (!Objects.equals(b.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this brief.");
        }
        return pitchRepo.findByBriefIdOrderByCreatedAtDescIdDesc(briefId).stream().map(this::toPitchDto).toList();
    }

    @Transactional
    public Map<String, Object> submitPhPitch(ProductionHouse ph, Long briefId, Map<String, Object> body) {
        SponsorshipBrief brief = briefRepo.findById(briefId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brief not found."));
        if (!"OPEN".equalsIgnoreCase(brief.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This sponsorship brief is closed.");
        }
        Long projId = parseLong(body.get("projectId"));
        String projTitle = str(body.get("projectTitle"));
        if (projId != null) {
            ProductionProject p = projectRepo.findByIdAndProductionHouseId(projId, ph.getId()).orElse(null);
            if (p != null) projTitle = p.getProjectTitle();
        }
        SponsorshipPitch pitch = new SponsorshipPitch();
        pitch.setBriefId(brief.getId());
        pitch.setBrandId(brief.getBrandId());
        pitch.setProductionHouseId(ph.getId());
        pitch.setProductionHouseName(nonBlank(ph.getCompanyName(), "Production House"));
        pitch.setProjectId(projId);
        pitch.setProjectTitle(nonBlank(projTitle, "Upcoming Studio Project"));
        pitch.setIntegrationIdea(str(body.get("integrationIdea")));
        pitch.setScreenTime(nonBlank(str(body.get("screenTime")), "30–45 sec"));
        pitch.setReleasePlan(nonBlank(str(body.get("releasePlan")), "Theatrical + OTT"));
        pitch.setPitchDeckUrl(str(body.get("pitchDeckUrl")));
        pitch.setSponsorshipTier(nonBlank(str(body.get("sponsorshipTier")), "In-Scene Placement"));
        pitch.setDealType(normalizeDealType(nonBlank(str(body.get("dealType")), brief.getDealType())));
        pitch.setQuotedPrice("BARTER".equals(pitch.getDealType()) ? BigDecimal.ZERO : nz(parseDecimal(body.get("quotedPrice"))));
        pitch.setStatus("PENDING");
        return toPitchDto(pitchRepo.save(pitch));
    }

    @Transactional
    public Map<String, Object> acceptPitch(BrandProfile brand, Long pitchId) {
        SponsorshipPitch pitch = pitchRepo.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pitch not found."));
        if (!Objects.equals(pitch.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this pitch.");
        }
        if ("ACCEPTED".equalsIgnoreCase(pitch.getStatus()) && pitch.getConvertedDealId() != null) {
            return toDealDto(dealRepo.findById(pitch.getConvertedDealId()).orElseThrow());
        }

        pitch.setStatus("ACCEPTED");
        SponsorshipBrief brief = briefRepo.findById(pitch.getBriefId()).orElse(null);
        if (brief != null) {
            brief.setStatus("CLOSED");
            briefRepo.save(brief);
        }

        SponsorshipDeal deal = new SponsorshipDeal();
        deal.setBrandId(brand.getId());
        deal.setBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        deal.setProductionHouseId(pitch.getProductionHouseId());
        deal.setProductionHouseName(nonBlank(pitch.getProductionHouseName(), "Production House"));
        deal.setProjectId(pitch.getProjectId());
        deal.setProjectTitle(nonBlank(pitch.getProjectTitle(), brief != null ? brief.getTitle() : "Studio Project"));
        deal.setBriefId(pitch.getBriefId());
        deal.setPitchId(pitch.getId());
        deal.setSourceType("PITCH_ACCEPTED");
        deal.setSponsorshipTier(nonBlank(pitch.getSponsorshipTier(), "In-Scene Placement"));
        deal.setDealType(nonBlank(pitch.getDealType(), "CASH"));
        applyAmounts(deal, nz(pitch.getQuotedPrice()));
        deal.setProductDetails(brief != null ? brief.getProductName() : "");
        deal.setIntegrationNotes(pitch.getIntegrationIdea());
        deal.setScreenTimeTerms(nonBlank(pitch.getScreenTime(), "Min 30 seconds"));
        deal.setReleaseWindow(nonBlank(pitch.getReleasePlan(),
                brief != null && brief.getReleaseFrom() != null ? brief.getReleaseFrom() + " – " + (brief.getReleaseTo() != null ? brief.getReleaseTo() : "TBD") : "TBD"));
        deal.setStatus("PENDING_AGREEMENT");
        deal.setDealMemoText(generateDealMemo(deal));
        deal = dealRepo.save(deal);

        pitch.setConvertedDealId(deal.getId());
        pitchRepo.save(pitch);

        return toDealDto(deal);
    }

    @Transactional
    public Map<String, Object> declinePitch(Long brandId, Long pitchId) {
        SponsorshipPitch pitch = pitchRepo.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pitch not found."));
        if (!Objects.equals(pitch.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this pitch.");
        }
        pitch.setStatus("DECLINED");
        return toPitchDto(pitchRepo.save(pitch));
    }

    // ==================== 4. DEALS, AGREEMENT, PAYMENTS & DELIVERABLES ====================

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBrandDeals(Long brandId) {
        return dealRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId).stream().map(this::toDealDto).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPhDeals(Long phId) {
        return dealRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(phId).stream().map(this::toDealDto).toList();
    }

    @Transactional
    public Map<String, Object> phRespondDeal(ProductionHouse ph, Long dealId, String action) {
        SponsorshipDeal deal = dealRepo.findById(dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        if (!Objects.equals(deal.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
        }
        String act = str(action).toUpperCase();
        if ("ACCEPT".equals(act)) {
            deal.setStatus("PENDING_AGREEMENT");
            if (deal.getSourceOfferId() != null) {
                offerRepo.findById(deal.getSourceOfferId()).ifPresent(o -> { o.setStatus("ACCEPTED"); offerRepo.save(o); });
            }
        } else if ("DECLINE".equals(act)) {
            deal.setStatus("DECLINED");
            if (deal.getSourceOfferId() != null) {
                offerRepo.findById(deal.getSourceOfferId()).ifPresent(o -> { o.setStatus("DECLINED"); offerRepo.save(o); });
            }
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE.");
        }
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> signDeal(Long dealId, String role, Long actorId, String signerName, String signatureData) {
        SponsorshipDeal deal = dealRepo.findById(dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        if ("BRAND".equalsIgnoreCase(role)) {
            if (!Objects.equals(deal.getBrandId(), actorId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
            }
            deal.setBrandSigned(true);
            deal.setBrandSignedBy(nonBlank(signerName, deal.getBrandName()));
            deal.setBrandSignedAt(LocalDateTime.now());
            if (signatureData != null && !signatureData.isBlank()) deal.setBrandSignatureData(signatureData);
        } else if ("PRODUCTION_HOUSE".equalsIgnoreCase(role)) {
            if (!Objects.equals(deal.getProductionHouseId(), actorId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
            }
            deal.setPhSigned(true);
            deal.setPhSignedBy(nonBlank(signerName, deal.getProductionHouseName()));
            deal.setPhSignedAt(LocalDateTime.now());
            if (signatureData != null && !signatureData.isBlank()) deal.setPhSignatureData(signatureData);
        }

        if (deal.isBrandSigned() && deal.isPhSigned()) {
            if (deal.getBaseAmount() == null || deal.getBaseAmount().compareTo(BigDecimal.ZERO) <= 0) {
                deal.setStatus("BARTER_ACTIVE");
            } else if ("PENDING_AGREEMENT".equals(deal.getStatus()) || "REQUEST_SENT".equals(deal.getStatus()) || "PITCH_ACCEPTED".equals(deal.getStatus())) {
                deal.setStatus("PENDING_PAYMENT");
            }
        } else {
            if ("REQUEST_SENT".equals(deal.getStatus()) || "PITCH_ACCEPTED".equals(deal.getStatus())) {
                deal.setStatus("PENDING_AGREEMENT");
            }
        }
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> recordOnlinePayment(Long brandId, Long dealId, Map<String, Object> body) {
        SponsorshipDeal deal = requireBrandDeal(brandId, dealId);
        if (!deal.isBrandSigned() || !deal.isPhSigned()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both Brand and Production House must sign the agreement before payment.");
        }
        String milestone = nonBlank(str(body.get("milestoneType")), deal.isAdvancePaid() ? "FINAL" : "ADVANCE").toUpperCase();
        String txRef = nonBlank(str(body.get("paymentRef")), "RZP-SPN-" + System.currentTimeMillis());

        BigDecimal halfBase = deal.getBaseAmount().divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        BigDecimal halfGst = halfBase.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal halfTotal = halfBase.add(halfGst);
        String invNo = "EW-SPN-" + deal.getId() + "-" + milestone.substring(0, 3) + "-" + (System.currentTimeMillis() % 10000);

        SponsorshipPayment pay = new SponsorshipPayment();
        pay.setDealId(deal.getId());
        pay.setBrandId(deal.getBrandId());
        pay.setProductionHouseId(deal.getProductionHouseId());
        pay.setProjectTitle(deal.getProjectTitle());
        pay.setMilestoneType(milestone);
        pay.setPaymentMode("ONLINE");
        pay.setBaseAmount(halfBase);
        pay.setGstAmount(halfGst);
        pay.setTotalAmount(halfTotal);
        pay.setTransactionRef(txRef);
        pay.setPaymentDate(LocalDate.now());
        pay.setInvoiceNumber(invNo);
        pay.setStatus("PAID");
        pay.setConfirmedAt(LocalDateTime.now());
        paymentRepo.save(pay);

        if ("ADVANCE".equals(milestone)) {
            deal.setAdvancePaid(true);
            deal.setAdvancePaidAt(LocalDateTime.now());
            deal.setAdvancePaymentMode("ONLINE");
            deal.setAdvancePaymentRef(txRef);
            deal.setAdvanceInvoiceNo(invNo);
            deal.setStatus("ACTIVE_WORK");
        } else {
            deal.setFinalPaid(true);
            deal.setFinalPaidAt(LocalDateTime.now());
            deal.setFinalPaymentMode("ONLINE");
            deal.setFinalPaymentRef(txRef);
            deal.setFinalInvoiceNo(invNo);
            deal.setStatus("COMPLETED");
        }
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> submitOfflinePayment(Long brandId, Long dealId, Map<String, Object> body) {
        SponsorshipDeal deal = requireBrandDeal(brandId, dealId);
        if (!deal.isBrandSigned() || !deal.isPhSigned()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both Brand and Production House must sign the agreement before payment.");
        }
        String milestone = nonBlank(str(body.get("milestoneType")), deal.isAdvancePaid() ? "FINAL" : "ADVANCE").toUpperCase();
        String utr = nonBlank(str(body.get("transactionRef")), str(body.get("referenceNumber")));
        String offlineMethod = nonBlank(str(body.get("offlineMethod")), "NEFT_RTGS").toUpperCase();
        String receiptUrl = str(body.get("receiptUrl"));
        if ("CASH".equals(offlineMethod)) {
            if (utr.isBlank()) {
                utr = "CASH-" + deal.getId() + "-" + System.currentTimeMillis();
            }
        } else if (utr.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Reference / voucher number is required.");
        }
        BigDecimal halfBase = deal.getBaseAmount().divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        BigDecimal halfGst = halfBase.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal paidAmt = nz(parseDecimal(body.get("amountPaid")));
        if (paidAmt.compareTo(BigDecimal.ZERO) <= 0) paidAmt = halfBase.add(halfGst);

        String invNo = "EW-SPN-" + deal.getId() + "-" + milestone.substring(0, 3) + "-" + (System.currentTimeMillis() % 10000);
        SponsorshipPayment pay = new SponsorshipPayment();
        pay.setDealId(deal.getId());
        pay.setBrandId(deal.getBrandId());
        pay.setProductionHouseId(deal.getProductionHouseId());
        pay.setProjectTitle(deal.getProjectTitle());
        pay.setMilestoneType(milestone);
        pay.setPaymentMode("OFFLINE");
        pay.setOfflineMethod(offlineMethod);
        pay.setBaseAmount(halfBase);
        pay.setGstAmount(halfGst);
        pay.setTotalAmount(paidAmt);
        pay.setTransactionRef(utr);
        pay.setPaymentDate(parseDate(body.get("paymentDate")) != null ? parseDate(body.get("paymentDate")) : LocalDate.now());
        pay.setReceiptUrl(receiptUrl);
        boolean isCash = "CASH".equals(offlineMethod);
        String pendingStatus = isCash ? "CASH_CONFIRMATION_PENDING" : "OFFLINE_PROOF_SUBMITTED";
        pay.setInvoiceNumber(invNo);
        pay.setBrandCashConfirmed(isCash);
        pay.setProductionCashConfirmed(false);
        pay.setStatus(pendingStatus);
        paymentRepo.save(pay);

        deal.setStatus(pendingStatus);
        if ("ADVANCE".equals(milestone)) {
            deal.setAdvancePaymentMode("OFFLINE");
            deal.setAdvancePaymentRef(utr);
            deal.setAdvanceInvoiceNo(invNo);
        } else {
            deal.setFinalPaymentMode("OFFLINE");
            deal.setFinalPaymentRef(utr);
            deal.setFinalInvoiceNo(invNo);
        }
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional(readOnly = true)
    public Long getDealBrandId(Long dealId) {
        return dealRepo.findById(dealId)
                .map(SponsorshipDeal::getBrandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
    }

    @Transactional
    public Map<String, Object> phConfirmLatestOfflinePayment(ProductionHouse ph, Long dealId) {
        SponsorshipPayment latest = paymentRepo.findByDealIdOrderByCreatedAtDescIdDesc(dealId).stream()
                .filter(p -> "OFFLINE_PROOF_SUBMITTED".equalsIgnoreCase(p.getStatus())
                        || "CASH_CONFIRMATION_PENDING".equalsIgnoreCase(p.getStatus()))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No pending offline payment proof found for this deal."));
        return phConfirmOfflinePayment(ph, dealId, latest.getId());
    }

    @Transactional
    public Map<String, Object> phConfirmOfflinePayment(ProductionHouse ph, Long dealId, Long paymentId) {
        SponsorshipDeal deal = dealRepo.findById(dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        if (!Objects.equals(deal.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
        }
        SponsorshipPayment pay = paymentRepo.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        boolean isCash = "CASH".equalsIgnoreCase(pay.getOfflineMethod());
        if (isCash) {
            pay.setProductionCashConfirmed(true);
            if (!pay.isBrandCashConfirmed()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Brand cash handover confirmation is required first.");
            }
            pay.setStatus("PAID");
        } else {
            pay.setStatus("CONFIRMED");
        }
        pay.setConfirmedAt(LocalDateTime.now());
        paymentRepo.save(pay);

        if ("ADVANCE".equalsIgnoreCase(pay.getMilestoneType())) {
            deal.setAdvancePaid(true);
            deal.setAdvancePaidAt(LocalDateTime.now());
            deal.setStatus("ACTIVE_WORK");
        } else {
            deal.setFinalPaid(true);
            deal.setFinalPaidAt(LocalDateTime.now());
            deal.setStatus("COMPLETED");
        }
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> phDisputeOfflinePayment(ProductionHouse ph, Long dealId, Long paymentId) {
        SponsorshipDeal deal = dealRepo.findById(dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        if (!Objects.equals(deal.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
        }
        SponsorshipPayment pay = paymentRepo.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        pay.setStatus("DISPUTED");
        paymentRepo.save(pay);
        deal.setStatus("DISPUTED");
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBrandTransactions(Long brandId) {
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> seenDealMilestone = new HashSet<>();
        for (SponsorshipPayment p : paymentRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brandId)) {
            if (isConfirmedPayment(p)) {
                out.add(toTransactionDto(p, true));
                seenDealMilestone.add(p.getDealId() + ":" + String.valueOf(p.getMilestoneType()).toUpperCase());
            }
        }
        // Backfill any existing confirmed deals without a matching SponsorshipPayment row
        for (SponsorshipDeal d : dealRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId)) {
            appendBackfillTransactions(d, true, seenDealMilestone, out);
        }
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPhTransactions(Long phId) {
        List<Map<String, Object>> out = new ArrayList<>();
        Set<String> seenDealMilestone = new HashSet<>();
        for (SponsorshipPayment p : paymentRepo.findByProductionHouseIdOrderByCreatedAtDescIdDesc(phId)) {
            if (isConfirmedPayment(p)) {
                out.add(toTransactionDto(p, false));
                seenDealMilestone.add(p.getDealId() + ":" + String.valueOf(p.getMilestoneType()).toUpperCase());
            }
        }
        for (SponsorshipDeal d : dealRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(phId)) {
            appendBackfillTransactions(d, false, seenDealMilestone, out);
        }
        return out;
    }

    private boolean isConfirmedPayment(SponsorshipPayment p) {
        if (p == null) return false;
        String s = String.valueOf(p.getStatus()).toUpperCase();
        return "PAID".equals(s) || "CONFIRMED".equals(s) || "COMPLETED".equals(s)
                || ("CASH".equalsIgnoreCase(p.getOfflineMethod()) && p.isBrandCashConfirmed() && p.isProductionCashConfirmed());
    }

    private void appendBackfillTransactions(SponsorshipDeal d, boolean forBrand, Set<String> seen, List<Map<String, Object>> out) {
        BigDecimal halfBase = nz(d.getBaseAmount()).divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        BigDecimal halfGst = halfBase.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        if (d.isAdvancePaid() && !seen.contains(d.getId() + ":ADVANCE")) {
            out.add(backfillDto(d, "ADVANCE", d.getAdvanceInvoiceNo(), d.getAdvancePaymentMode(), d.getAdvancePaymentRef(), d.getAdvancePaidAt(), halfBase, halfGst, forBrand));
        }
        if (d.isFinalPaid() && !seen.contains(d.getId() + ":FINAL")) {
            out.add(backfillDto(d, "FINAL", d.getFinalInvoiceNo(), d.getFinalPaymentMode(), d.getFinalPaymentRef(), d.getFinalPaidAt(), halfBase, halfGst, forBrand));
        }
    }

    private Map<String, Object> backfillDto(SponsorshipDeal d, String milestone, String inv, String mode, String ref, LocalDateTime paidAt, BigDecimal base, BigDecimal gst, boolean forBrand) {
        Map<String, Object> m = new LinkedHashMap<>();
        String invNo = nonBlank(inv, "INV-SP-2026-" + d.getId() + "-" + milestone.substring(0, 3));
        m.put("id", invNo);
        m.put("transactionId", invNo);
        m.put("invoiceNumber", invNo);
        m.put("dealId", d.getId());
        m.put("projectTitle", nonBlank(d.getProjectTitle(), "Sponsorship Deal"));
        m.put("brandName", d.getBrandName());
        m.put("productionHouseName", d.getProductionHouseName());
        m.put("counterpartyName", forBrand ? d.getProductionHouseName() : d.getBrandName());
        m.put("milestoneType", "ADVANCE".equalsIgnoreCase(milestone) ? "ADVANCE 50%" : "FINAL 50%");
        m.put("paymentMode", "ONLINE".equalsIgnoreCase(mode) ? "ONLINE" : "OFFLINE - " + nonBlank(mode, "NEFT/RTGS"));
        m.put("referenceNumber", nonBlank(ref, "—"));
        m.put("baseAmount", base);
        m.put("gstAmount", gst);
        m.put("totalAmount", base.add(gst));
        m.put("mutualCashConfirmed", false);
        m.put("confirmedAt", paidAt != null ? paidAt : d.getUpdatedAt());
        m.put("status", "CONFIRMED");
        m.put("receiptUrl", "");
        return m;
    }

    private Map<String, Object> toTransactionDto(SponsorshipPayment p, boolean forBrand) {
        SponsorshipDeal d = dealRepo.findById(p.getDealId()).orElse(null);
        boolean mutualCash = "CASH".equalsIgnoreCase(p.getOfflineMethod())
                && p.isBrandCashConfirmed() && p.isProductionCashConfirmed();
        String invNo = nonBlank(p.getInvoiceNumber(), "INV-SP-2026-" + p.getId());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("transactionId", invNo);
        m.put("invoiceNumber", invNo);
        m.put("dealId", p.getDealId());
        m.put("projectTitle", nonBlank(p.getProjectTitle(), d != null ? d.getProjectTitle() : "Sponsorship Deal"));
        m.put("brandName", d != null ? d.getBrandName() : "Brand");
        m.put("productionHouseName", d != null ? d.getProductionHouseName() : "Production House");
        m.put("counterpartyName", d != null ? (forBrand ? d.getProductionHouseName() : d.getBrandName()) : "Partner");
        m.put("milestoneType", "ADVANCE".equalsIgnoreCase(p.getMilestoneType()) ? "ADVANCE 50%" : "FINAL 50%");
        m.put("paymentMode", "OFFLINE".equalsIgnoreCase(p.getPaymentMode())
                ? "OFFLINE - " + nonBlank(p.getOfflineMethod(), "NEFT/RTGS").replace("NEFT_RTGS", "NEFT/RTGS")
                : "ONLINE");
        m.put("offlineMethod", p.getOfflineMethod());
        m.put("referenceNumber", p.getTransactionRef());
        m.put("baseAmount", p.getBaseAmount());
        m.put("gstAmount", p.getGstAmount());
        m.put("totalAmount", p.getTotalAmount());
        m.put("brandCashConfirmed", p.isBrandCashConfirmed());
        m.put("productionCashConfirmed", p.isProductionCashConfirmed());
        m.put("mutualCashConfirmed", mutualCash);
        m.put("confirmedAt", p.getConfirmedAt() != null ? p.getConfirmedAt() : p.getCreatedAt());
        m.put("status", mutualCash ? "CONFIRMED (BOTH PARTIES)" : "CONFIRMED");
        m.put("receiptUrl", p.getReceiptUrl());
        return m;
    }

    @Transactional
    public Map<String, Object> updateBrandAssets(Long brandId, Long dealId, Map<String, Object> body) {
        SponsorshipDeal deal = requireBrandDeal(brandId, dealId);
        if (body.containsKey("brandAdVideoUrl")) {
            String v = normalizeUrl(str(body.get("brandAdVideoUrl")));
            deal.setBrandAdVideoUrl(v.isEmpty() ? null : v);
        }
        if (body.containsKey("brandPosterUrl")) {
            String p = normalizeUrl(str(body.get("brandPosterUrl")));
            deal.setBrandPosterUrl(p.isEmpty() ? null : p);
        }
        if (body.containsKey("brandPromoGuidelines")) {
            String g = str(body.get("brandPromoGuidelines"));
            deal.setBrandPromoGuidelines(g.isEmpty() ? null : g);
        }
        deal.setBrandAssetsUpdatedAt(LocalDateTime.now());
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> phSubmitDeliverable(ProductionHouse ph, Long dealId, Map<String, Object> body) {
        SponsorshipDeal deal = dealRepo.findById(dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        if (!Objects.equals(deal.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
        }
        String rawUrl = str(body.get("mediaUrl"));
        if (rawUrl.isEmpty()) rawUrl = str(body.get("demoUrl"));
        rawUrl = rawUrl.trim();
        if (!rawUrl.isEmpty()
                && !rawUrl.startsWith("http://")
                && !rawUrl.startsWith("https://")
                && !rawUrl.startsWith("/")) {
            rawUrl = "https://" + rawUrl;
        }
        deal.setDraftMediaUrl(rawUrl);
        deal.setDraftNotes(str(body.get("notes")));
        deal.setDraftSubmittedAt(LocalDateTime.now());
        if (!deal.isPhSigned()) {
            deal.setPhSigned(true);
            String signer = (ph.getCompanyName() != null && !ph.getCompanyName().isBlank())
                    ? ph.getCompanyName()
                    : nonBlank(deal.getProductionHouseName(), "Production House");
            deal.setPhSignedBy(signer);
            deal.setPhSignedAt(LocalDateTime.now());
        }
        deal.setStatus("DEMO_SUBMITTED");
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> approveDeliverable(Long brandId, Long dealId) {
        SponsorshipDeal deal = requireBrandDeal(brandId, dealId);
        deal.setDeliverableApproved(true);
        deal.setDeliverableApprovedAt(LocalDateTime.now());
        if (deal.getBaseAmount() == null || deal.getBaseAmount().compareTo(BigDecimal.ZERO) <= 0 || deal.isFinalPaid()) {
            deal.setStatus("COMPLETED");
        } else {
            deal.setStatus("FINAL_PAYMENT_PENDING");
        }
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional
    public Map<String, Object> requestRevision(Long brandId, Long dealId, String feedback) {
        SponsorshipDeal deal = requireBrandDeal(brandId, dealId);
        deal.setRevisionFeedback(feedback);
        deal.setStatus("REVISION_REQUESTED");
        return toDealDto(dealRepo.save(deal));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listBrandPayments(Long brandId) {
        return paymentRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brandId).stream().map(this::toPaymentDto).toList();
    }

    // ==================== HELPERS ====================

    private SponsorshipDeal requireBrandDeal(Long brandId, Long dealId) {
        SponsorshipDeal deal = dealRepo.findById(dealId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Deal not found."));
        if (!Objects.equals(deal.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this deal.");
        }
        return deal;
    }

    private void applyAmounts(SponsorshipDeal deal, BigDecimal baseAmt) {
        BigDecimal safeBase = nz(baseAmt).setScale(2, RoundingMode.HALF_UP);
        BigDecimal gst = safeBase.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        deal.setBaseAmount(safeBase);
        deal.setGstAmount(gst);
        deal.setTotalAmountWithGst(safeBase.add(gst));
    }

    private String generateDealMemo(SponsorshipDeal d) {
        return "STANDARD SPONSORSHIP DEAL MEMO — ENTERTAINMENT WORLD™\n"
                + "Brand: " + d.getBrandName() + "\n"
                + "Production House: " + d.getProductionHouseName() + "\n"
                + "Project: " + d.getProjectTitle() + "\n"
                + "Sponsorship Tier: " + d.getSponsorshipTier() + " (" + d.getDealType() + ")\n"
                + "Release Window: " + d.getReleaseWindow() + "\n"
                + "Screen-Time / Exclusivity: " + d.getScreenTimeTerms() + "\n"
                + "Deliverables / Integration: " + nonBlank(d.getIntegrationNotes(), nonBlank(d.getProductDetails(), "As mutually agreed")) + "\n"
                + "Base Fee: ₹" + d.getBaseAmount().toPlainString() + " | GST (18%): ₹" + d.getGstAmount().toPlainString()
                + " | Total: ₹" + d.getTotalAmountWithGst().toPlainString() + "\n"
                + "Payment Terms: 50% Advance after dual e-signature + 50% Final Balance after deliverable approval (Online or verified Offline NEFT/RTGS/Cheque).";
    }

    private Map<String, Object> toBriefDto(SponsorshipBrief b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("brandId", b.getBrandId());
        m.put("brandName", b.getBrandName());
        m.put("title", b.getTitle());
        m.put("productName", b.getProductName());
        m.put("targetFormats", b.getTargetFormats());
        m.put("integrationType", b.getIntegrationType());
        m.put("targetAudience", b.getTargetAudience());
        m.put("targetLanguages", b.getTargetLanguages());
        m.put("releaseFrom", b.getReleaseFrom());
        m.put("releaseTo", b.getReleaseTo());
        m.put("budgetMin", b.getBudgetMin());
        m.put("budgetMax", b.getBudgetMax());
        m.put("dealType", b.getDealType());
        m.put("description", b.getDescription());
        m.put("productShippingRequired", b.isProductShippingRequired());
        m.put("status", b.getStatus());
        m.put("createdAt", b.getCreatedAt());
        return m;
    }

    private Map<String, Object> toPitchDto(SponsorshipPitch p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("briefId", p.getBriefId());
        m.put("brandId", p.getBrandId());
        m.put("productionHouseId", p.getProductionHouseId());
        m.put("productionHouseName", p.getProductionHouseName());
        m.put("projectId", p.getProjectId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("integrationIdea", p.getIntegrationIdea());
        m.put("screenTime", p.getScreenTime());
        m.put("releasePlan", p.getReleasePlan());
        m.put("pitchDeckUrl", p.getPitchDeckUrl());
        m.put("sponsorshipTier", p.getSponsorshipTier());
        m.put("dealType", p.getDealType());
        m.put("quotedPrice", p.getQuotedPrice());
        m.put("status", p.getStatus());
        m.put("convertedDealId", p.getConvertedDealId());
        m.put("createdAt", p.getCreatedAt());
        return m;
    }

    private Map<String, Object> toPaymentDto(SponsorshipPayment p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("dealId", p.getDealId());
        m.put("projectTitle", p.getProjectTitle());
        m.put("milestoneType", p.getMilestoneType());
        m.put("paymentMode", p.getPaymentMode());
        m.put("offlineMethod", p.getOfflineMethod());
        m.put("brandCashConfirmed", p.isBrandCashConfirmed());
        m.put("productionCashConfirmed", p.isProductionCashConfirmed());
        m.put("baseAmount", p.getBaseAmount());
        m.put("gstAmount", p.getGstAmount());
        m.put("totalAmount", p.getTotalAmount());
        m.put("transactionRef", p.getTransactionRef());
        m.put("paymentDate", p.getPaymentDate());
        m.put("receiptUrl", p.getReceiptUrl());
        m.put("invoiceNumber", p.getInvoiceNumber());
        m.put("status", p.getStatus());
        m.put("confirmedAt", p.getConfirmedAt());
        m.put("createdAt", p.getCreatedAt());
        return m;
    }

    private Map<String, Object> toDealDto(SponsorshipDeal d) {
        BigDecimal halfBase = nz(d.getBaseAmount()).divide(new BigDecimal("2"), 2, RoundingMode.HALF_UP);
        BigDecimal halfGst = halfBase.multiply(GST_RATE).setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", d.getId());
        m.put("brandId", d.getBrandId());
        m.put("brandName", d.getBrandName());
        m.put("productionHouseId", d.getProductionHouseId());
        m.put("productionHouseName", d.getProductionHouseName());
        m.put("projectId", d.getProjectId());
        m.put("projectTitle", d.getProjectTitle());
        m.put("briefId", d.getBriefId());
        m.put("pitchId", d.getPitchId());
        m.put("sourceType", d.getSourceType());
        m.put("sponsorshipTier", d.getSponsorshipTier());
        m.put("dealType", d.getDealType());
        m.put("baseAmount", d.getBaseAmount());
        m.put("gstAmount", d.getGstAmount());
        m.put("totalAmountWithGst", d.getTotalAmountWithGst());
        m.put("milestoneBaseAmount", halfBase);
        m.put("milestoneGstAmount", halfGst);
        m.put("milestoneTotalWithGst", halfBase.add(halfGst));
        m.put("productDetails", d.getProductDetails());
        m.put("integrationNotes", d.getIntegrationNotes());
        m.put("screenTimeTerms", d.getScreenTimeTerms());
        m.put("releaseWindow", d.getReleaseWindow());
        m.put("status", d.getStatus());
        m.put("dealMemoText", d.getDealMemoText());
        m.put("brandSigned", d.isBrandSigned());
        m.put("brandSignedBy", d.getBrandSignedBy());
        m.put("brandSignedAt", d.getBrandSignedAt());
        m.put("brandSignatureData", d.getBrandSignatureData());
        m.put("phSigned", d.isPhSigned());
        m.put("phSignedBy", d.getPhSignedBy());
        m.put("phSignedAt", d.getPhSignedAt());
        m.put("phSignatureData", d.getPhSignatureData());
        m.put("advancePaid", d.isAdvancePaid());
        m.put("advancePaidAt", d.getAdvancePaidAt());
        m.put("advancePaymentMode", d.getAdvancePaymentMode());
        m.put("advancePaymentRef", d.getAdvancePaymentRef());
        m.put("advanceInvoiceNo", d.getAdvanceInvoiceNo());
        m.put("finalPaid", d.isFinalPaid());
        m.put("finalPaidAt", d.getFinalPaidAt());
        m.put("finalPaymentMode", d.getFinalPaymentMode());
        m.put("finalPaymentRef", d.getFinalPaymentRef());
        m.put("finalInvoiceNo", d.getFinalInvoiceNo());
        String draftUrl = d.getDraftMediaUrl() == null ? "" : d.getDraftMediaUrl().trim();
        boolean isVideoFile = draftUrl.toLowerCase().matches(".*\\.(mp4|mov|webm)(\\?.*)?$") || draftUrl.startsWith("/uploads/");
        m.put("draftMediaUrl", draftUrl);
        m.put("demoUrl", draftUrl);
        m.put("demoType", draftUrl.isEmpty() ? null : (isVideoFile ? "VIDEO_FILE" : "LINK"));
        m.put("draftNotes", d.getDraftNotes());
        m.put("draftSubmittedAt", d.getDraftSubmittedAt());
        m.put("brandAdVideoUrl", d.getBrandAdVideoUrl() != null ? d.getBrandAdVideoUrl() : "");
        m.put("brandPosterUrl", d.getBrandPosterUrl() != null ? d.getBrandPosterUrl() : "");
        m.put("brandPromoGuidelines", d.getBrandPromoGuidelines() != null ? d.getBrandPromoGuidelines() : "");
        m.put("brandAssetsUpdatedAt", d.getBrandAssetsUpdatedAt());
        m.put("deliverableApproved", d.isDeliverableApproved());
        m.put("deliverableApprovedAt", d.getDeliverableApprovedAt());
        m.put("revisionFeedback", d.getRevisionFeedback());
        m.put("payments", paymentRepo.findByDealIdOrderByCreatedAtDescIdDesc(d.getId()).stream().map(this::toPaymentDto).toList());
        m.put("updatedAt", d.getUpdatedAt());
        return m;
    }

    private boolean isFilterSet(String v) { return v != null && !v.isBlank() && !"ALL".equalsIgnoreCase(v.trim()); }
    private boolean containsIgnoreCase(String haystack, String needle) {
        return haystack != null && needle != null && haystack.toLowerCase().contains(needle.trim().toLowerCase());
    }
    private boolean industryMatchesGenre(String industry, String projText) {
        if (industry.contains("tech") && (projText.contains("sci") || projText.contains("thriller") || projText.contains("youth") || projText.contains("gen-z"))) return true;
        if (industry.contains("fashion") || industry.contains("beauty") || industry.contains("lifestyle")) return projText.contains("rom") || projText.contains("music") || projText.contains("drama") || projText.contains("web");
        if (industry.contains("food") || industry.contains("fmcg") || industry.contains("beverage")) return projText.contains("family") || projText.contains("comedy") || projText.contains("reality");
        return false;
    }
    private boolean anyKeywordOverlap(String a, String b) {
        for (String w : a.split("\\W+")) {
            if (w.length() >= 4 && b.contains(w)) return true;
        }
        return false;
    }
    private String normalizeDealType(String v) {
        String u = str(v).toUpperCase().replace(" ", "_").replace("+", "AND");
        if (u.contains("BARTER") && u.contains("CASH")) return "CASH_AND_BARTER";
        if (u.contains("BARTER")) return "BARTER";
        return "CASH";
    }
    private String normalizeUrl(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.isEmpty()) return "";
        if (t.startsWith("http://") || t.startsWith("https://") || t.startsWith("/")) return t;
        return "https://" + t;
    }
    private String str(Object v) { return v == null ? "" : String.valueOf(v).trim(); }
    private String nonBlank(String v, String fallback) { return v != null && !v.isBlank() ? v : fallback; }
    private BigDecimal nz(BigDecimal v) { return v != null ? v : BigDecimal.ZERO; }
    private Long parseLong(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try { return Long.parseLong(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }
    private BigDecimal parseDecimal(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try { return new BigDecimal(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }
    private LocalDate parseDate(Object v) {
        if (v == null || String.valueOf(v).isBlank()) return null;
        try { return LocalDate.parse(String.valueOf(v).trim()); } catch (Exception e) { return null; }
    }
}
