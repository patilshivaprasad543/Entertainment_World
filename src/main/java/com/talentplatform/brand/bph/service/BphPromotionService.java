package com.talentplatform.brand.bph.service;

import com.example.demo.model.ProductionHouse;
import com.example.demo.repository.ProductionHouseRepository;
import com.talentplatform.brand.bph.model.*;
import com.talentplatform.brand.bph.repository.*;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.PaymentInvoice;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.repository.PaymentInvoiceRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class BphPromotionService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> LIST_STRING = new TypeReference<>() {};
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final BphPromotionRequestRepository requestRepo;
    private final BphInvitationRepository invitationRepo;
    private final BphPitchRepository pitchRepo;
    private final BphProposalRepository proposalRepo;
    private final BphAgreementRepository agreementRepo;
    private final BphMilestoneRepository milestoneRepo;
    private final BphMessageRepository messageRepo;
    private final BphNotificationRepository notificationRepo;
    private final BphReviewRepository reviewRepo;
    private final BphPortfolioItemRepository portfolioRepo;
    private final BrandProfileRepository brandRepo;
    private final ProductionHouseRepository phRepo;
    private final PaymentInvoiceRepository invoiceRepo;

    public BphPromotionService(
            BphPromotionRequestRepository requestRepo,
            BphInvitationRepository invitationRepo,
            BphPitchRepository pitchRepo,
            BphProposalRepository proposalRepo,
            BphAgreementRepository agreementRepo,
            BphMilestoneRepository milestoneRepo,
            BphMessageRepository messageRepo,
            BphNotificationRepository notificationRepo,
            BphReviewRepository reviewRepo,
            BphPortfolioItemRepository portfolioRepo,
            BrandProfileRepository brandRepo,
            ProductionHouseRepository phRepo,
            PaymentInvoiceRepository invoiceRepo
    ) {
        this.requestRepo = requestRepo;
        this.invitationRepo = invitationRepo;
        this.pitchRepo = pitchRepo;
        this.proposalRepo = proposalRepo;
        this.agreementRepo = agreementRepo;
        this.milestoneRepo = milestoneRepo;
        this.messageRepo = messageRepo;
        this.notificationRepo = notificationRepo;
        this.reviewRepo = reviewRepo;
        this.portfolioRepo = portfolioRepo;
        this.brandRepo = brandRepo;
        this.phRepo = phRepo;
        this.invoiceRepo = invoiceRepo;
    }

    // ==================== DIRECTORY HELPERS ====================

    public List<Map<String, Object>> listProductionHouses(String city, String q) {
        String cityF = norm(city).toLowerCase();
        String qF = norm(q).toLowerCase();
        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductionHouse ph : phRepo.findAllByOrderBySubmittedAtDescIdDesc()) {
            if (ph.isSuspended()) continue;
            if (!cityF.isEmpty() && !norm(ph.getCity()).toLowerCase().contains(cityF)) continue;
            if (!qF.isEmpty()) {
                String blob = (norm(ph.getCompanyName()) + " " + norm(ph.getCity()) + " " + norm(ph.getDescription())).toLowerCase();
                if (!blob.contains(qF)) continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", ph.getId());
            m.put("companyName", ph.getCompanyName());
            m.put("city", ph.getCity());
            m.put("state", ph.getState());
            m.put("companyType", ph.getCompanyType());
            m.put("description", ph.getDescription());
            m.put("logoUrl", ph.getLogoUrl());
            m.put("websiteUrl", ph.getWebsiteUrl());
            m.put("instagramUrl", ph.getInstagramUrl());
            m.put("youtubeUrl", ph.getYoutubeUrl());
            m.put("verifiedBadge", ph.isVerifiedBadge());
            m.put("verificationStatus", ph.getVerificationStatus());
            m.put("officialEmail", ph.getOfficialEmail());
            m.put("portfolioCount", portfolioRepo.findByProductionHouseIdOrderByCompletedAtDescIdDesc(ph.getId()).size());
            out.add(m);
        }
        return out;
    }

    public List<Map<String, Object>> listBrands(String q) {
        String qF = norm(q).toLowerCase();
        List<Map<String, Object>> out = new ArrayList<>();
        for (BrandProfile b : brandRepo.findAll()) {
            String name = b.getBrandName() != null && !b.getBrandName().isBlank() ? b.getBrandName() : "Brand #" + b.getId();
            if (!qF.isEmpty()) {
                String blob = (name + " " + norm(b.getIndustryCategory()) + " " + norm(b.getAboutCompany())).toLowerCase();
                if (!blob.contains(qF)) continue;
            }
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", b.getId());
            m.put("brandName", name);
            m.put("industryCategory", b.getIndustryCategory());
            m.put("logoUrl", b.getLogoUrl());
            m.put("aboutCompany", b.getAboutCompany());
            m.put("websiteUrl", b.getWebsiteUrl());
            out.add(m);
        }
        return out;
    }

    // ==================== BRAND: PROMOTION REQUESTS ====================

    @Transactional
    public Map<String, Object> createRequest(BrandProfile brand, Map<String, Object> body) {
        String productName = requireText(body, "productName", "Product name is required.");
        BphPromotionRequest req = new BphPromotionRequest();
        req.setBrandId(brand.getId());
        req.setBrandName(firstNonBlank(str(body, "brandName"), brand.getBrandName(), "Brand #" + brand.getId()));
        req.setInitiatedBy("BRAND");
        req.setProductName(productName);
        applyRequestFields(req, body);

        boolean publish = bool(body.get("publish"));
        req.setMarketplacePublished(publish);
        req.setStatus(publish ? BphRequestStatus.PUBLISHED : BphRequestStatus.DRAFT);
        req = requestRepo.save(req);

        addSystemMessage(req.getId(), publish
                ? "Promotion Request published to the marketplace."
                : "Promotion Request saved as draft.");
        return toRequestDto(req, "BRAND");
    }

    @Transactional
    public Map<String, Object> updateRequest(BrandProfile brand, Long requestId, Map<String, Object> body) {
        BphPromotionRequest req = requireBrandRequest(brand.getId(), requestId);
        if (req.getStatus().getStageIndex() >= BphRequestStatus.AGREEMENT_SIGNED.getStageIndex()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot edit scope after the agreement is signed.");
        }
        if (body.containsKey("productName")) {
            String pn = str(body, "productName");
            if (!pn.isBlank()) req.setProductName(pn);
        }
        if (body.containsKey("brandName")) {
            String bn = str(body, "brandName");
            if (!bn.isBlank()) req.setBrandName(bn);
        }
        applyRequestFields(req, body);
        if (body.containsKey("publish") && bool(body.get("publish"))) {
            req.setMarketplacePublished(true);
            if (req.getStatus() == BphRequestStatus.DRAFT) {
                req.setStatus(BphRequestStatus.PUBLISHED);
                addSystemMessage(req.getId(), "Promotion Request published to the marketplace.");
            }
        }
        req = requestRepo.save(req);
        return toRequestDto(req, "BRAND");
    }

    @Transactional
    public Map<String, Object> publishRequest(BrandProfile brand, Long requestId) {
        BphPromotionRequest req = requireBrandRequest(brand.getId(), requestId);
        if (req.getStatus() != BphRequestStatus.DRAFT && req.getStatus() != BphRequestStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Only draft Promotion Requests can be published.");
        }
        req.setMarketplacePublished(true);
        req.setStatus(BphRequestStatus.PUBLISHED);
        req = requestRepo.save(req);
        addSystemMessage(req.getId(), "Promotion Request published to the marketplace.");
        return toRequestDto(req, "BRAND");
    }

    public List<Map<String, Object>> listBrandRequests(Long brandId, String status, String platform, String city,
                                                       BigDecimal budgetMax, LocalDate deadlineBefore) {
        List<BphPromotionRequest> list = requestRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId);
        return filterRequests(list, status, platform, city, budgetMax, deadlineBefore, "BRAND");
    }

    public List<Map<String, Object>> listMarketplaceRequests(Long phId, String platform, String city,
                                                             BigDecimal budgetMin, BigDecimal budgetMax,
                                                             LocalDate deadlineBefore) {
        List<BphRequestStatus> openStatuses = List.of(
                BphRequestStatus.PUBLISHED,
                BphRequestStatus.PROPOSAL_RECEIVED,
                BphRequestStatus.SHORTLISTED,
                BphRequestStatus.IN_NEGOTIATION
        );
        List<BphPromotionRequest> list = requestRepo.findByMarketplacePublishedTrueAndStatusInOrderByCreatedAtDescIdDesc(openStatuses);

        // Also include requests this production house was specifically invited to
        Set<Long> seen = new HashSet<>();
        List<BphPromotionRequest> combined = new ArrayList<>();
        for (BphPromotionRequest r : list) {
            if (seen.add(r.getId())) combined.add(r);
        }
        for (BphInvitation inv : invitationRepo.findByProductionHouseIdOrderByCreatedAtDesc(phId)) {
            if (seen.add(inv.getRequestId())) {
                requestRepo.findById(inv.getRequestId()).ifPresent(r -> {
                    if (openStatuses.contains(r.getStatus())) combined.add(r);
                });
            }
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (BphPromotionRequest r : combined) {
            if (!matchesFilters(r, null, platform, city, budgetMax, deadlineBefore)) continue;
            if (budgetMin != null && r.getBudgetMax() != null && r.getBudgetMax().compareTo(budgetMin) < 0) continue;
            Map<String, Object> dto = toRequestDto(r, "PRODUCTION_HOUSE");
            dto.put("alreadyProposed", proposalRepo.findByRequestIdAndProductionHouseId(r.getId(), phId).isPresent());
            dto.put("invited", invitationRepo.findByRequestIdAndProductionHouseId(r.getId(), phId).isPresent());
            out.add(dto);
        }
        return out;
    }

    public Map<String, Object> getRequestDetail(Long requestId, String viewerRole, Long viewerId) {
        BphPromotionRequest req = requireRequest(requestId);
        enforceRequestReadAccess(req, viewerRole, viewerId);

        Map<String, Object> dto = toRequestDto(req, viewerRole);
        dto.put("invitations", invitationRepo.findByRequestIdOrderByCreatedAtDesc(requestId).stream().map(this::toInvitationDto).toList());

        List<BphProposal> proposals = proposalRepo.findByRequestIdOrderByCreatedAtDescIdDesc(requestId);
        if ("PRODUCTION_HOUSE".equals(viewerRole)) {
            proposals = proposals.stream().filter(p -> Objects.equals(p.getProductionHouseId(), viewerId)).toList();
        }
        dto.put("proposals", proposals.stream().map(this::toProposalDto).toList());

        dto.put("agreementVersions", agreementRepo.findByRequestIdOrderByVersionDesc(requestId).stream().map(this::toAgreementDto).toList());
        dto.put("milestones", milestoneRepo.findByRequestIdOrderBySequenceNoAsc(requestId).stream().map(this::toMilestoneDto).toList());
        dto.put("reviews", reviewRepo.findByRequestIdOrderByCreatedAtDesc(requestId).stream().map(this::toReviewDto).toList());
        dto.put("messages", messageRepo.findByRequestIdOrderByCreatedAtAscIdAsc(requestId).stream().map(this::toMessageDto).toList());
        return dto;
    }

    // ==================== INVITATIONS ====================

    @Transactional
    public Map<String, Object> inviteProductionHouse(BrandProfile brand, Long requestId, Long phId, String message) {
        BphPromotionRequest req = requireBrandRequest(brand.getId(), requestId);
        ProductionHouse ph = phRepo.findById(phId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production house not found."));

        BphInvitation inv = invitationRepo.findByRequestIdAndProductionHouseId(requestId, phId)
                .orElseGet(BphInvitation::new);
        inv.setRequestId(requestId);
        inv.setBrandId(brand.getId());
        inv.setProductionHouseId(ph.getId());
        inv.setProductionHouseName(ph.getCompanyName());
        inv.setMessage(norm(message));
        inv.setStatus("INVITED");
        inv = invitationRepo.save(inv);

        if (req.getStatus() == BphRequestStatus.DRAFT) {
            req.setStatus(BphRequestStatus.PUBLISHED);
            requestRepo.save(req);
        }

        notify("PRODUCTION_HOUSE", ph.getId(), req.getId(),
                "New Promotion Request Invitation",
                brand.getBrandName() + " invited you to submit a proposal for \"" + req.getProductName() + "\".");
        addSystemMessage(req.getId(), brand.getBrandName() + " invited " + ph.getCompanyName() + " to this Promotion Request.");
        return toInvitationDto(inv);
    }

    public List<Map<String, Object>> listBrandInvitations(Long brandId) {
        return invitationRepo.findByBrandIdOrderByCreatedAtDesc(brandId).stream().map(this::toInvitationDto).toList();
    }

    public List<Map<String, Object>> listPhInvitations(Long phId) {
        return invitationRepo.findByProductionHouseIdOrderByCreatedAtDesc(phId).stream().map(inv -> {
            Map<String, Object> dto = toInvitationDto(inv);
            requestRepo.findById(inv.getRequestId()).ifPresent(r -> {
                dto.put("productName", r.getProductName());
                dto.put("brandName", r.getBrandName());
                dto.put("city", r.getCity());
                dto.put("budgetRangeLabel", r.getBudgetRangeLabel());
                dto.put("deadline", r.getDeadline());
                dto.put("requestStatus", r.getStatus().name());
                dto.put("requestStatusLabel", r.getStatus().getLabel());
            });
            return dto;
        }).toList();
    }

    // ==================== PITCHES (PRODUCTION HOUSE -> BRAND) ====================

    @Transactional
    public Map<String, Object> submitPitch(ProductionHouse ph, Map<String, Object> body) {
        Long brandId = parseLong(body.get("brandId"));
        if (brandId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a brand.");
        }
        BrandProfile brand = brandRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found."));
        String productName = requireText(body, "productName", "Product name is required.");

        BphPitch pitch = new BphPitch();
        pitch.setBrandId(brand.getId());
        pitch.setBrandName(firstNonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        pitch.setProductionHouseId(ph.getId());
        pitch.setProductionHouseName(ph.getCompanyName());
        pitch.setProductName(productName);
        pitch.setKeyMessage(str(body, "keyMessage"));
        pitch.setTargetAudience(str(body, "targetAudience"));
        pitch.setPlatformsJson(toJsonList(body.get("platforms")));
        pitch.setDeliverablesJson(toJsonList(body.get("deliverables")));
        pitch.setProposedBudget(parseDecimal(body.get("proposedBudget")));
        pitch.setCity(firstNonBlank(str(body, "city"), ph.getCity()));
        pitch.setTargetDeadline(parseDate(body.get("targetDeadline")));
        pitch.setTimeline(str(body, "timeline"));
        pitch.setConceptDescription(str(body, "conceptDescription"));
        pitch.setPastWorkLinksJson(toJsonList(body.get("pastWorkLinks")));
        Integer revs = parseInt(body.get("revisionsIncluded"));
        pitch.setRevisionsIncluded(revs != null && revs >= 0 ? revs : 2);
        pitch.setNotes(str(body, "notes"));
        pitch.setStatus("SUBMITTED");
        pitch = pitchRepo.save(pitch);

        notify("BRAND", brand.getId(), null,
                "New Production House Pitch",
                ph.getCompanyName() + " pitched a product promotion for \"" + pitch.getProductName() + "\".");
        return toPitchDto(pitch);
    }

    public List<Map<String, Object>> listBrandPitches(Long brandId) {
        return pitchRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId).stream().map(this::toPitchDto).toList();
    }

    public List<Map<String, Object>> listPhPitches(Long phId) {
        return pitchRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(phId).stream().map(this::toPitchDto).toList();
    }

    @Transactional
    public Map<String, Object> respondToPitch(BrandProfile brand, Long pitchId, String action, Map<String, Object> body) {
        BphPitch pitch = pitchRepo.findById(pitchId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pitch not found."));
        if (!Objects.equals(pitch.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this pitch.");
        }
        String act = norm(action).toUpperCase();
        if ("DECLINE".equals(act)) {
            pitch.setStatus("DECLINED");
            pitchRepo.save(pitch);
            notify("PRODUCTION_HOUSE", pitch.getProductionHouseId(), null,
                    "Pitch Declined",
                    brand.getBrandName() + " declined your pitch for \"" + pitch.getProductName() + "\".");
            return toPitchDto(pitch);
        }
        if ("COUNTER".equals(act) || "COUNTER_OFFER".equals(act)) {
            pitch.setStatus("COUNTER_OFFERED");
            pitch.setCounterOfferBudget(parseDecimal(body.get("counterOfferBudget")));
            pitch.setCounterOfferNotes(str(body, "counterOfferNotes"));
            pitchRepo.save(pitch);
            notify("PRODUCTION_HOUSE", pitch.getProductionHouseId(), null,
                    "Pitch Counter-Offer Received",
                    brand.getBrandName() + " sent a counter-offer for \"" + pitch.getProductName() + "\".");
            return toPitchDto(pitch);
        }
        if ("ACCEPT".equals(act)) {
            if (pitch.getConvertedRequestId() != null) {
                Map<String, Object> dto = toPitchDto(pitch);
                dto.put("convertedRequestId", pitch.getConvertedRequestId());
                return dto;
            }
            BigDecimal agreedBudget = pitch.getCounterOfferBudget() != null
                    ? pitch.getCounterOfferBudget()
                    : (pitch.getProposedBudget() != null ? pitch.getProposedBudget() : BigDecimal.ZERO);

            // Convert pitch into a Promotion Request following the exact same flow!
            BphPromotionRequest req = new BphPromotionRequest();
            req.setBrandId(brand.getId());
            req.setBrandName(firstNonBlank(brand.getBrandName(), pitch.getBrandName()));
            req.setAcceptedProductionHouseId(pitch.getProductionHouseId());
            req.setAcceptedProductionHouseName(pitch.getProductionHouseName());
            req.setSourcePitchId(pitch.getId());
            req.setInitiatedBy("PRODUCTION_HOUSE");
            req.setStatus(BphRequestStatus.IN_NEGOTIATION);
            req.setProductName(pitch.getProductName());
            req.setKeyMessage(pitch.getKeyMessage());
            req.setTargetAudience(pitch.getTargetAudience());
            req.setPlatformsJson(pitch.getPlatformsJson());
            req.setDeliverablesJson(pitch.getDeliverablesJson());
            req.setBudgetMin(agreedBudget);
            req.setBudgetMax(agreedBudget);
            req.setBudgetRangeLabel(formatMoney(agreedBudget));
            req.setAgreedAmount(agreedBudget);
            req.setDeadline(pitch.getTargetDeadline());
            req.setCity(pitch.getCity());
            req.setNotes(pitch.getNotes());
            req.setMarketplacePublished(false);
            req = requestRepo.save(req);

            // Create the accepted proposal record so both routes share identical data shape
            BphProposal prop = new BphProposal();
            prop.setRequestId(req.getId());
            prop.setBrandId(brand.getId());
            prop.setProductionHouseId(pitch.getProductionHouseId());
            prop.setProductionHouseName(pitch.getProductionHouseName());
            prop.setConceptDescription(firstNonBlank(pitch.getConceptDescription(), "Accepted from Production House pitch."));
            prop.setQuotation(agreedBudget);
            prop.setTimeline(pitch.getTimeline());
            prop.setPastWorkLinksJson(pitch.getPastWorkLinksJson());
            prop.setRevisionsIncluded(pitch.getRevisionsIncluded() != null ? pitch.getRevisionsIncluded() : 2);
            prop.setStatus("ACCEPTED");
            prop = proposalRepo.save(prop);

            req.setAcceptedProposalId(prop.getId());
            requestRepo.save(req);

            // Auto-generate the digital agreement & milestones
            generateAgreement(req, prop, "Auto-generated from accepted Production House pitch.");
            generateDefaultMilestones(req, agreedBudget);

            pitch.setStatus("ACCEPTED");
            pitch.setConvertedRequestId(req.getId());
            pitchRepo.save(pitch);

            addSystemMessage(req.getId(), "Pitch accepted and converted into Promotion Request #" + req.getId()
                    + ". Digital Agreement v1 auto-generated for both parties to review and accept.");
            notify("PRODUCTION_HOUSE", pitch.getProductionHouseId(), req.getId(),
                    "Pitch Accepted — Agreement Ready",
                    brand.getBrandName() + " accepted your pitch for \"" + pitch.getProductName()
                            + "\". Please review and accept the digital agreement.");

            Map<String, Object> res = toPitchDto(pitch);
            res.put("request", toRequestDto(req, "BRAND"));
            return res;
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported pitch action: " + action);
    }

    // ==================== PROPOSALS ====================

    @Transactional
    public Map<String, Object> submitProposal(ProductionHouse ph, Long requestId, Map<String, Object> body) {
        BphPromotionRequest req = requireRequest(requestId);
        if (!req.isMarketplacePublished() && invitationRepo.findByRequestIdAndProductionHouseId(requestId, ph.getId()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "This Promotion Request is not open for proposals.");
        }
        if (req.getStatus().getStageIndex() >= BphRequestStatus.AGREEMENT_SIGNED.getStageIndex()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This Promotion Request is already locked under an agreement.");
        }

        String concept = requireText(body, "conceptDescription", "Concept description is required.");
        BigDecimal quotation = parseDecimal(body.get("quotation"));
        if (quotation == null || quotation.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A valid quotation amount is required.");
        }

        BphProposal prop = proposalRepo.findByRequestIdAndProductionHouseId(requestId, ph.getId())
                .orElseGet(BphProposal::new);
        prop.setRequestId(requestId);
        prop.setBrandId(req.getBrandId());
        prop.setProductionHouseId(ph.getId());
        prop.setProductionHouseName(ph.getCompanyName());
        prop.setConceptDescription(concept);
        prop.setQuotation(quotation);
        prop.setTimeline(str(body, "timeline"));
        prop.setTeamDetails(str(body, "teamDetails"));
        prop.setPastWorkLinksJson(toJsonList(body.get("pastWorkLinks")));
        Integer revs = parseInt(body.get("revisionsIncluded"));
        prop.setRevisionsIncluded(revs != null && revs >= 0 ? revs : 2);
        prop.setValidityDate(parseDate(body.get("validityDate")));
        prop.setStatus("SUBMITTED");
        prop = proposalRepo.save(prop);

        invitationRepo.findByRequestIdAndProductionHouseId(requestId, ph.getId()).ifPresent(inv -> {
            inv.setStatus("RESPONDED");
            invitationRepo.save(inv);
        });

        if (req.getStatus() == BphRequestStatus.PUBLISHED || req.getStatus() == BphRequestStatus.DRAFT) {
            req.setStatus(BphRequestStatus.PROPOSAL_RECEIVED);
            requestRepo.save(req);
        }

        notify("BRAND", req.getBrandId(), req.getId(),
                "Proposal Received",
                ph.getCompanyName() + " submitted a proposal (" + formatMoney(quotation) + ") for \"" + req.getProductName() + "\".");
        addSystemMessage(req.getId(), ph.getCompanyName() + " submitted a proposal for " + formatMoney(quotation) + ".");
        return toProposalDto(prop);
    }

    public List<Map<String, Object>> listBrandProposals(Long brandId) {
        return proposalRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId).stream().map(p -> {
            Map<String, Object> dto = toProposalDto(p);
            requestRepo.findById(p.getRequestId()).ifPresent(r -> {
                dto.put("productName", r.getProductName());
                dto.put("city", r.getCity());
                dto.put("budgetRangeLabel", r.getBudgetRangeLabel());
                dto.put("deadline", r.getDeadline());
                dto.put("requestStatus", r.getStatus().name());
                dto.put("requestStatusLabel", r.getStatus().getLabel());
            });
            return dto;
        }).toList();
    }

    public List<Map<String, Object>> listPhProposals(Long phId) {
        return proposalRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(phId).stream().map(p -> {
            Map<String, Object> dto = toProposalDto(p);
            requestRepo.findById(p.getRequestId()).ifPresent(r -> {
                dto.put("productName", r.getProductName());
                dto.put("brandName", r.getBrandName());
                dto.put("city", r.getCity());
                dto.put("deadline", r.getDeadline());
                dto.put("requestStatus", r.getStatus().name());
                dto.put("requestStatusLabel", r.getStatus().getLabel());
            });
            return dto;
        }).toList();
    }

    @Transactional
    public Map<String, Object> brandProposalAction(BrandProfile brand, Long proposalId, String action, Map<String, Object> body) {
        BphProposal prop = proposalRepo.findById(proposalId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Proposal not found."));
        BphPromotionRequest req = requireBrandRequest(brand.getId(), prop.getRequestId());

        String act = norm(action).toUpperCase();
        if ("SHORTLIST".equals(act)) {
            prop.setShortlisted(true);
            prop.setStatus("SHORTLISTED");
            proposalRepo.save(prop);
            if (req.getStatus() == BphRequestStatus.PROPOSAL_RECEIVED || req.getStatus() == BphRequestStatus.PUBLISHED) {
                req.setStatus(BphRequestStatus.SHORTLISTED);
                requestRepo.save(req);
            }
            notify("PRODUCTION_HOUSE", prop.getProductionHouseId(), req.getId(),
                    "Proposal Shortlisted",
                    brand.getBrandName() + " shortlisted your proposal for \"" + req.getProductName() + "\".");
            addSystemMessage(req.getId(), prop.getProductionHouseName() + "'s proposal was shortlisted.");
            return toProposalDto(prop);
        }

        if ("COUNTER".equals(act) || "COUNTER_OFFER".equals(act)) {
            BigDecimal counter = parseDecimal(body.get("counterQuotation"));
            if (counter == null || counter.compareTo(BigDecimal.ZERO) <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid counter-offer quotation.");
            }
            prop.setCounterQuotation(counter);
            prop.setCounterNote(str(body, "counterNote"));
            prop.setStatus("COUNTER_OFFERED");
            proposalRepo.save(prop);
            req.setStatus(BphRequestStatus.IN_NEGOTIATION);
            requestRepo.save(req);
            notify("PRODUCTION_HOUSE", prop.getProductionHouseId(), req.getId(),
                    "Counter-Offer Received",
                    brand.getBrandName() + " sent a counter-offer of " + formatMoney(counter) + " for \"" + req.getProductName() + "\".");
            addSystemMessage(req.getId(), "Brand sent a counter-offer of " + formatMoney(counter) + " to " + prop.getProductionHouseName() + ".");
            return toProposalDto(prop);
        }

        if ("DECLINE".equals(act)) {
            prop.setStatus("DECLINED");
            proposalRepo.save(prop);
            notify("PRODUCTION_HOUSE", prop.getProductionHouseId(), req.getId(),
                    "Proposal Declined",
                    brand.getBrandName() + " declined your proposal for \"" + req.getProductName() + "\".");
            return toProposalDto(prop);
        }

        if ("ACCEPT".equals(act)) {
            BigDecimal agreedAmount = prop.getCounterQuotation() != null ? prop.getCounterQuotation() : prop.getQuotation();
            prop.setStatus("ACCEPTED");
            proposalRepo.save(prop);

            // Decline other competing proposals for the same single-unit Promotion Request
            for (BphProposal other : proposalRepo.findByRequestIdOrderByCreatedAtDescIdDesc(req.getId())) {
                if (!Objects.equals(other.getId(), prop.getId()) && !"DECLINED".equals(other.getStatus())) {
                    other.setStatus("DECLINED");
                    proposalRepo.save(other);
                }
            }

            req.setAcceptedProductionHouseId(prop.getProductionHouseId());
            req.setAcceptedProductionHouseName(prop.getProductionHouseName());
            req.setAcceptedProposalId(prop.getId());
            req.setAgreedAmount(agreedAmount);
            req.setAgreementAcceptedByBrand(false);
            req.setAgreementAcceptedByPh(false);
            req.setMarketplacePublished(false);
            req.setStatus(BphRequestStatus.IN_NEGOTIATION);
            req = requestRepo.save(req);

            BphAgreement agr = generateAgreement(req, prop, "Auto-generated from accepted proposal (" + formatMoney(agreedAmount) + ").");
            generateDefaultMilestones(req, agreedAmount);

            notify("PRODUCTION_HOUSE", prop.getProductionHouseId(), req.getId(),
                    "Proposal Accepted — Agreement Ready",
                    brand.getBrandName() + " accepted your proposal for \"" + req.getProductName()
                            + "\". Please review and accept Agreement v" + agr.getVersion() + " to begin.");
            addSystemMessage(req.getId(), "Proposal from " + prop.getProductionHouseName() + " accepted at "
                    + formatMoney(agreedAmount) + ". Digital Agreement v" + agr.getVersion() + " auto-generated.");

            Map<String, Object> out = toProposalDto(prop);
            out.put("agreement", toAgreementDto(agr));
            out.put("requestStatus", req.getStatus().name());
            return out;
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported proposal action: " + action);
    }

    // ==================== AGREEMENT / CONTRACT (REQUIRED STEP) ====================

    private BphAgreement generateAgreement(BphPromotionRequest req, BphProposal prop, String changeSummary) {
        List<BphAgreement> existing = agreementRepo.findByRequestIdOrderByVersionDesc(req.getId());
        int nextVersion = existing.isEmpty() ? 1 : existing.get(0).getVersion() + 1;
        for (BphAgreement old : existing) {
            if (old.isCurrentVersion()) {
                old.setCurrentVersion(false);
                if (!"SIGNED".equals(old.getStatus())) old.setStatus("SUPERSEDED");
                agreementRepo.save(old);
            }
        }

        BrandProfile brand = brandRepo.findById(req.getBrandId()).orElse(null);
        ProductionHouse ph = phRepo.findById(req.getAcceptedProductionHouseId()).orElse(null);

        BigDecimal total = req.getAgreedAmount() != null ? req.getAgreedAmount() : prop.getQuotation();
        int revisions = prop.getRevisionsIncluded() != null ? prop.getRevisionsIncluded() : 2;
        List<String> deliverables = parseJsonList(req.getDeliverablesJson());
        List<String> platforms = parseJsonList(req.getPlatformsJson());
        String delivText = deliverables.isEmpty() ? "As mutually defined in the Promotion Request scope." : String.join(", ", deliverables);
        String platText = platforms.isEmpty() ? "Digital & Broadcast platforms" : String.join(", ", platforms);

        BigDecimal advAmt = total.multiply(BigDecimal.valueOf(30)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal midAmt = total.multiply(BigDecimal.valueOf(40)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal finAmt = total.subtract(advAmt).subtract(midAmt);

        BphAgreement agr = new BphAgreement();
        agr.setRequestId(req.getId());
        agr.setVersion(nextVersion);
        agr.setCurrentVersion(true);
        agr.setStatus("PENDING_ACCEPTANCE");
        agr.setTotalPrice(total);
        agr.setRevisionsIncluded(revisions);
        agr.setChangeSummary(changeSummary);

        agr.setBrandAndPhDetails(
                "Brand: " + firstNonBlank(req.getBrandName(), brand != null ? brand.getBrandName() : "Brand")
                        + (brand != null && brand.getAccountEmail() != null ? " (" + brand.getAccountEmail() + ")" : "")
                        + (brand != null && brand.getGstin() != null && !brand.getGstin().isBlank() ? ", GSTIN: " + brand.getGstin() : "")
                        + "\nProduction House: " + firstNonBlank(req.getAcceptedProductionHouseName(), ph != null ? ph.getCompanyName() : "Production House")
                        + (ph != null && ph.getOfficialEmail() != null ? " (" + ph.getOfficialEmail() + ")" : "")
                        + (ph != null && ph.getCity() != null ? ", City: " + ph.getCity() : "")
                        + (ph != null && ph.getGstin() != null && !ph.getGstin().isBlank() ? ", GSTIN: " + ph.getGstin() : "")
                        + "\nProduct: " + req.getProductName()
                        + "\nPromotion Request ID: #" + req.getId()
        );

        agr.setDeliverablesAndSpecs(
                "Deliverables: " + delivText
                        + "\nTarget Platforms: " + platText
                        + "\nKey Message: " + firstNonBlank(req.getKeyMessage(), "Per brief")
                        + "\nTarget Audience: " + firstNonBlank(req.getTargetAudience(), "General audience")
                        + "\nCreative Concept: " + firstNonBlank(prop.getConceptDescription(), "Per accepted proposal")
        );

        agr.setTimelineAndMilestones(
                "Estimated Timeline: " + firstNonBlank(prop.getTimeline(), "As scheduled")
                        + "\nFinal Deadline: " + (req.getDeadline() != null ? req.getDeadline().toString() : "To be confirmed")
                        + "\nMilestone 1 — Advance & Pre-Production Kickoff (30%)"
                        + "\nMilestone 2 — Draft Production Cut & Review (40%)"
                        + "\nMilestone 3 — Final Master Delivery & Sign-Off (30%)"
        );

        agr.setPriceAndPaymentSchedule(
                "Total Agreed Price: " + formatMoney(total) + " (exclusive of applicable taxes)"
                        + "\n1. Advance Payment (30%): " + formatMoney(advAmt) + " — payable after both parties accept this agreement."
                        + "\n2. Draft Approval Milestone (40%): " + formatMoney(midAmt) + " — released upon brand approval of the draft."
                        + "\n3. Final Delivery Milestone (30%): " + formatMoney(finAmt) + " — released upon delivery and approval of final master files."
        );

        agr.setRevisionTerms(
                "This agreement includes up to " + revisions + " round(s) of consolidated creative revisions per milestone at no additional charge. "
                        + "Additional revisions beyond the included count may be quoted separately with written approval from both parties."
        );

        agr.setUsageRightsOwnershipTerritory(
                "Upon full payment of all milestones, the Brand receives full commercial usage rights to the final approved deliverables "
                        + "across the agreed platforms (" + platText + ") in India and digital global channels for a standard 24-month commercial term "
                        + "unless extended in writing. Raw project files remain with the Production House unless separately purchased. "
                        + "The Production House may showcase finished work in its Entertainment World portfolio."
        );

        agr.setCancellationDelayRefundTerms(
                "Cancellation before Advance Paid: no cancellation fee. "
                        + "Cancellation after Advance Paid and before draft submission: refund of unspent advance after deducting documented pre-production costs (capped at 30%). "
                        + "Unapproved delays exceeding 7 business days past a milestone due date allow the Brand to request a revised schedule or raise a dispute. "
                        + "If cancellation occurs after Draft Review approval, completed milestones remain payable."
        );

        agr.setDisputeHandlingTerms(
                "In the event of any disagreement regarding deliverables, quality, timelines, or payments, both parties agree to first attempt good-faith resolution "
                        + "inside the Promotion Request chat within 5 business days. If unresolved, either party may mark the request as Disputed for platform mediation "
                        + "before pursuing external arbitration under Indian law (jurisdiction: " + firstNonBlank(req.getCity(), "India") + ")."
        );

        return agreementRepo.save(agr);
    }

    private void generateDefaultMilestones(BphPromotionRequest req, BigDecimal total) {
        List<BphMilestone> existing = milestoneRepo.findByRequestIdOrderBySequenceNoAsc(req.getId());
        if (!existing.isEmpty()) return;

        BigDecimal advAmt = total.multiply(BigDecimal.valueOf(30)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal midAmt = total.multiply(BigDecimal.valueOf(40)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal finAmt = total.subtract(advAmt).subtract(midAmt);
        LocalDate base = req.getDeadline() != null ? req.getDeadline() : LocalDate.now().plusDays(21);

        BphMilestone m1 = new BphMilestone();
        m1.setRequestId(req.getId());
        m1.setSequenceNo(1);
        m1.setTitle("Advance & Pre-Production");
        m1.setDescription("Initial 30% advance after Agreement Signed to initiate scripting, casting, and shoot prep.");
        m1.setPercentage(30);
        m1.setAmount(advAmt);
        m1.setDueDate(LocalDate.now().plusDays(3));
        m1.setAdvanceMilestone(true);
        m1.setStatus("PENDING");

        BphMilestone m2 = new BphMilestone();
        m2.setRequestId(req.getId());
        m2.setSequenceNo(2);
        m2.setTitle("Draft Cut & Review");
        m2.setDescription("First complete draft upload for Brand review and revision feedback.");
        m2.setPercentage(40);
        m2.setAmount(midAmt);
        m2.setDueDate(base.minusDays(5).isBefore(LocalDate.now()) ? LocalDate.now().plusDays(7) : base.minusDays(5));
        m2.setAdvanceMilestone(false);
        m2.setStatus("PENDING");

        BphMilestone m3 = new BphMilestone();
        m3.setRequestId(req.getId());
        m3.setSequenceNo(3);
        m3.setTitle("Final Master Delivery");
        m3.setDescription("Final high-resolution deliverables for all agreed platforms.");
        m3.setPercentage(30);
        m3.setAmount(finAmt);
        m3.setDueDate(base);
        m3.setAdvanceMilestone(false);
        m3.setStatus("PENDING");

        milestoneRepo.saveAll(List.of(m1, m2, m3));
    }

    public List<Map<String, Object>> listBrandAgreements(Long brandId) {
        List<Long> reqIds = requestRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId).stream().map(BphPromotionRequest::getId).toList();
        if (reqIds.isEmpty()) return List.of();
        return agreementRepo.findByRequestIdInAndCurrentVersionTrueOrderByUpdatedAtDesc(reqIds).stream().map(this::enrichAgreementDto).toList();
    }

    public List<Map<String, Object>> listPhAgreements(Long phId) {
        List<Long> reqIds = requestRepo.findByAcceptedProductionHouseIdOrderByUpdatedAtDescIdDesc(phId).stream().map(BphPromotionRequest::getId).toList();
        if (reqIds.isEmpty()) return List.of();
        return agreementRepo.findByRequestIdInAndCurrentVersionTrueOrderByUpdatedAtDesc(reqIds).stream().map(this::enrichAgreementDto).toList();
    }

    @Transactional
    public Map<String, Object> acceptAgreement(Long requestId, String role, Long actorId, String actorName) {
        return acceptAgreement(requestId, role, actorId, actorName, null, null);
    }

    @Transactional
    public Map<String, Object> acceptAgreement(Long requestId, String role, Long actorId, String actorName,
                                               String signatureName, String signatureData) {
        BphPromotionRequest req = requireRequest(requestId);
        enforceRequestReadAccess(req, role, actorId);
        if (req.getAcceptedProductionHouseId() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No accepted proposal yet for this Promotion Request.");
        }

        BphAgreement agr = agreementRepo.findFirstByRequestIdAndCurrentVersionTrueOrderByVersionDesc(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement not found."));

        String cleanSigName = firstNonBlank(signatureName, actorName);
        String cleanSigData = (signatureData != null && signatureData.startsWith("data:image/")) ? signatureData : null;

        LocalDateTime now = LocalDateTime.now();
        if ("BRAND".equals(role)) {
            agr.setBrandAccepted(true);
            agr.setBrandAcceptedAt(now);
            agr.setBrandAcceptedBy(actorName);
            agr.setBrandSignatureName(cleanSigName);
            if (cleanSigData != null) agr.setBrandSignatureData(cleanSigData);
            req.setAgreementAcceptedByBrand(true);
        } else {
            agr.setPhAccepted(true);
            agr.setPhAcceptedAt(now);
            agr.setPhAcceptedBy(actorName);
            agr.setPhSignatureName(cleanSigName);
            if (cleanSigData != null) agr.setPhSignatureData(cleanSigData);
            req.setAgreementAcceptedByPh(true);
        }

        if (agr.isBrandAccepted() && agr.isPhAccepted()) {
            agr.setStatus("SIGNED");
            req.setStatus(BphRequestStatus.AGREEMENT_SIGNED);
            req.setAgreementSignedAt(now);
            addSystemMessage(req.getId(), "Agreement v" + agr.getVersion() + " accepted by both parties. Status updated to Agreement Signed. Brand may now pay the advance milestone to start production.");
            notify("BRAND", req.getBrandId(), req.getId(), "Agreement Signed",
                    "Both parties accepted Agreement v" + agr.getVersion() + " for \"" + req.getProductName() + "\". Please pay the advance to begin production.");
            notify("PRODUCTION_HOUSE", req.getAcceptedProductionHouseId(), req.getId(), "Agreement Signed",
                    "Both parties accepted Agreement v" + agr.getVersion() + " for \"" + req.getProductName() + "\". Waiting for Brand advance payment.");
        } else {
            agr.setStatus("PARTIALLY_ACCEPTED");
            String otherRole = "BRAND".equals(role) ? "PRODUCTION_HOUSE" : "BRAND";
            Long otherId = "BRAND".equals(role) ? req.getAcceptedProductionHouseId() : req.getBrandId();
            notify(otherRole, otherId, req.getId(), "Agreement Acceptance Pending",
                    actorName + " accepted Agreement v" + agr.getVersion() + " for \"" + req.getProductName() + "\". Your acceptance is required before work can begin.");
            addSystemMessage(req.getId(), actorName + " accepted Agreement v" + agr.getVersion() + ". Waiting for the other party to accept.");
        }

        agreementRepo.save(agr);
        requestRepo.save(req);
        return enrichAgreementDto(agr);
    }

    // ==================== EXECUTION: PAYMENTS, DRAFTS, APPROVALS, COMPLETION ====================

    @Transactional
    public Map<String, Object> payAdvanceMilestone(BrandProfile brand, Long requestId, String paymentRef) {
        BphPromotionRequest req = requireBrandRequest(brand.getId(), requestId);
        if (req.getStatus() != BphRequestStatus.AGREEMENT_SIGNED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Both parties must accept the agreement (status: Agreement Signed) before advance payment can be made.");
        }
        List<BphMilestone> milestones = milestoneRepo.findByRequestIdOrderBySequenceNoAsc(requestId);
        BphMilestone adv = milestones.stream().filter(BphMilestone::isAdvanceMilestone).findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Advance milestone not found."));

        LocalDateTime now = LocalDateTime.now();
        adv.setStatus("RELEASED");
        adv.setPaymentReleasedAt(now);
        adv.setPaymentRef(firstNonBlank(paymentRef, "EW-ADV-" + requestId + "-" + System.currentTimeMillis() % 100000));
        milestoneRepo.save(adv);

        req.setAdvancePaidAt(now);
        req.setStatus(BphRequestStatus.ADVANCE_PAID);
        requestRepo.save(req);

        recordBillingInvoice(brand.getId(), adv.getPaymentRef(), adv.getAmount(), "PAID");

        addSystemMessage(req.getId(), "Advance payment (" + formatMoney(adv.getAmount()) + ") confirmed. Ref: " + adv.getPaymentRef());
        notify("PRODUCTION_HOUSE", req.getAcceptedProductionHouseId(), req.getId(),
                "Advance Paid",
                brand.getBrandName() + " paid the advance (" + formatMoney(adv.getAmount()) + ") for \"" + req.getProductName() + "\". You can now start production.");
        return toMilestoneDto(adv);
    }

    @Transactional
    public Map<String, Object> startProduction(ProductionHouse ph, Long requestId) {
        BphPromotionRequest req = requirePhAssignedRequest(ph.getId(), requestId);
        if (req.getStatus() != BphRequestStatus.ADVANCE_PAID) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Production can begin only after the agreement is signed and advance is paid.");
        }
        req.setStatus(BphRequestStatus.IN_PRODUCTION);
        requestRepo.save(req);
        addSystemMessage(req.getId(), ph.getCompanyName() + " moved the Promotion Request to In Production.");
        notify("BRAND", req.getBrandId(), req.getId(), "In Production",
                ph.getCompanyName() + " started production for \"" + req.getProductName() + "\".");
        return toRequestDto(req, "PRODUCTION_HOUSE");
    }

    @Transactional
    public Map<String, Object> uploadMilestoneDraft(ProductionHouse ph, Long milestoneId, String draftUrl, String notes, boolean isFinal) {
        BphMilestone ms = milestoneRepo.findById(milestoneId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Milestone not found."));
        BphPromotionRequest req = requirePhAssignedRequest(ph.getId(), ms.getRequestId());

        if (req.getStatus().getStageIndex() < BphRequestStatus.ADVANCE_PAID.getStageIndex()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot upload deliverables before Agreement Signed and Advance Paid.");
        }
        if (draftUrl == null || draftUrl.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "File URL or uploaded file is required.");
        }

        LocalDateTime now = LocalDateTime.now();
        if (isFinal) {
            ms.setFinalFileUrl(draftUrl.trim());
            ms.setFinalNotes(norm(notes));
            ms.setFinalSubmittedAt(now);
            ms.setStatus("FINAL_DELIVERED");
            req.setStatus(BphRequestStatus.FINAL_DELIVERY);
        } else {
            ms.setDraftUrl(draftUrl.trim());
            ms.setDraftNotes(norm(notes));
            ms.setDraftSubmittedAt(now);
            ms.setStatus("DRAFT_SUBMITTED");
            req.setStatus(BphRequestStatus.DRAFT_REVIEW);
        }
        milestoneRepo.save(ms);
        requestRepo.save(req);

        addSystemMessage(req.getId(), ph.getCompanyName() + " uploaded " + (isFinal ? "final files" : "a draft") + " for \"" + ms.getTitle() + "\".");
        notify("BRAND", req.getBrandId(), req.getId(),
                isFinal ? "Final Delivery Uploaded" : "Draft Ready for Review",
                ph.getCompanyName() + " uploaded " + (isFinal ? "final files" : "a draft") + " for milestone \"" + ms.getTitle() + "\".");
        return toMilestoneDto(ms);
    }

    @Transactional
    public Map<String, Object> reviewMilestone(BrandProfile brand, Long milestoneId, String action, String feedback) {
        return reviewMilestone(brand, milestoneId, action, feedback, null);
    }

    @Transactional
    public Map<String, Object> reviewMilestone(BrandProfile brand, Long milestoneId, String action, String feedback, String paymentRef) {
        BphMilestone ms = milestoneRepo.findById(milestoneId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Milestone not found."));
        BphPromotionRequest req = requireBrandRequest(brand.getId(), ms.getRequestId());

        String act = norm(action).toUpperCase();
        if ("REQUEST_CHANGES".equals(act)) {
            ms.setStatus("CHANGES_REQUESTED");
            ms.setBrandFeedback(requireNonBlank(feedback, "Please include feedback comments when requesting changes."));
            ms.setRevisionCount((ms.getRevisionCount() == null ? 0 : ms.getRevisionCount()) + 1);
            milestoneRepo.save(ms);

            req.setStatus(BphRequestStatus.IN_PRODUCTION);
            requestRepo.save(req);

            addSystemMessage(req.getId(), "Brand requested changes on \"" + ms.getTitle() + "\": " + ms.getBrandFeedback());
            notify("PRODUCTION_HOUSE", req.getAcceptedProductionHouseId(), req.getId(),
                    "Changes Requested",
                    brand.getBrandName() + " requested changes on milestone \"" + ms.getTitle() + "\".");
            return toMilestoneDto(ms);
        }

        if ("APPROVE".equals(act)) {
            LocalDateTime now = LocalDateTime.now();
            ms.setBrandFeedback(norm(feedback));
            ms.setApprovedAt(now);
            ms.setStatus("RELEASED");
            ms.setPaymentReleasedAt(now);
            ms.setPaymentRef(firstNonBlank(paymentRef, "EW-MS-" + ms.getId() + "-" + System.currentTimeMillis() % 100000));
            milestoneRepo.save(ms);

            recordBillingInvoice(brand.getId(), ms.getPaymentRef(), ms.getAmount(), "PAID");

            // Check if all milestones are released -> mark Completed and save to PH portfolio
            List<BphMilestone> all = milestoneRepo.findByRequestIdOrderBySequenceNoAsc(req.getId());
            boolean allReleased = all.stream().allMatch(m -> "RELEASED".equals(m.getStatus()));
            if (allReleased) {
                req.setStatus(BphRequestStatus.COMPLETED);
                req.setCompletedAt(now);
                requestRepo.save(req);
                saveToPortfolio(req, all);
                addSystemMessage(req.getId(), "All milestones approved and released. Promotion Request marked Completed and saved to Production House portfolio.");
                notify("PRODUCTION_HOUSE", req.getAcceptedProductionHouseId(), req.getId(),
                        "Promotion Completed & Final Payment Released",
                        "\"" + req.getProductName() + "\" is complete! All milestone payments have been released.");
            } else {
                req.setStatus(BphRequestStatus.IN_PRODUCTION);
                requestRepo.save(req);
                addSystemMessage(req.getId(), "Brand approved \"" + ms.getTitle() + "\" and released " + formatMoney(ms.getAmount()) + ".");
                notify("PRODUCTION_HOUSE", req.getAcceptedProductionHouseId(), req.getId(),
                        "Milestone Approved & Paid",
                        brand.getBrandName() + " approved \"" + ms.getTitle() + "\" and released " + formatMoney(ms.getAmount()) + ".");
            }
            return toMilestoneDto(ms);
        }

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported milestone review action: " + action);
    }

    private void saveToPortfolio(BphPromotionRequest req, List<BphMilestone> milestones) {
        if (portfolioRepo.findByRequestId(req.getId()).isPresent()) return;
        String finalUrl = milestones.stream()
                .map(m -> firstNonBlank(m.getFinalFileUrl(), m.getDraftUrl()))
                .filter(u -> u != null && !u.isBlank())
                .reduce((a, b) -> b)
                .orElse("");
        BphPortfolioItem item = new BphPortfolioItem();
        item.setProductionHouseId(req.getAcceptedProductionHouseId());
        item.setRequestId(req.getId());
        item.setBrandName(req.getBrandName());
        item.setProductName(req.getProductName());
        item.setPlatformsJson(req.getPlatformsJson());
        item.setDeliverablesJson(req.getDeliverablesJson());
        item.setFinalFileUrl(finalUrl);
        item.setCompletedAt(LocalDateTime.now());
        portfolioRepo.save(item);
    }

    @Transactional
    public Map<String, Object> submitReview(Long requestId, String reviewerRole, Long reviewerId, Integer rating, String comment) {
        BphPromotionRequest req = requireRequest(requestId);
        enforceRequestReadAccess(req, reviewerRole, reviewerId);
        if (req.getStatus() != BphRequestStatus.COMPLETED) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ratings can be submitted once the Promotion Request is Completed.");
        }
        int r = rating == null ? 0 : rating;
        if (r < 1 || r > 5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }

        BphReview rev = reviewRepo.findByRequestIdAndReviewerRole(requestId, reviewerRole).orElseGet(BphReview::new);
        rev.setRequestId(requestId);
        rev.setReviewerRole(reviewerRole);
        rev.setReviewerId(reviewerId);
        if ("BRAND".equals(reviewerRole)) {
            rev.setRevieweeRole("PRODUCTION_HOUSE");
            rev.setRevieweeId(req.getAcceptedProductionHouseId());
        } else {
            rev.setRevieweeRole("BRAND");
            rev.setRevieweeId(req.getBrandId());
        }
        rev.setRating(r);
        rev.setComment(norm(comment));
        rev = reviewRepo.save(rev);

        notify(rev.getRevieweeRole(), rev.getRevieweeId(), req.getId(),
                "New Rating Received",
                "You received a " + r + "/5 rating for \"" + req.getProductName() + "\".");
        return toReviewDto(rev);
    }

    @Transactional
    public Map<String, Object> updateSpecialStatus(Long requestId, String actorRole, Long actorId, String statusAction, String reason) {
        BphPromotionRequest req = requireRequest(requestId);
        enforceRequestReadAccess(req, actorRole, actorId);
        String act = norm(statusAction).toUpperCase();
        if ("CANCEL".equals(act)) {
            if (req.getStatus().isTerminal()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This Promotion Request is already closed.");
            }
            req.setStatus(BphRequestStatus.CANCELLED);
            req.setCancelReason(norm(reason));
            requestRepo.save(req);
            addSystemMessage(req.getId(), "Promotion Request marked Cancelled" + (req.getCancelReason().isBlank() ? "." : ": " + req.getCancelReason()));
        } else if ("DISPUTE".equals(act)) {
            if (req.getStatus() == BphRequestStatus.CANCELLED) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cannot dispute a cancelled request.");
            }
            req.setStatus(BphRequestStatus.DISPUTED);
            req.setDisputeReason(requireNonBlank(reason, "Please describe the dispute reason."));
            requestRepo.save(req);
            addSystemMessage(req.getId(), "Promotion Request marked Disputed: " + req.getDisputeReason());
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid action: " + statusAction);
        }
        String otherRole = "BRAND".equals(actorRole) ? "PRODUCTION_HOUSE" : "BRAND";
        Long otherId = "BRAND".equals(actorRole) ? req.getAcceptedProductionHouseId() : req.getBrandId();
        if (otherId != null) {
            notify(otherRole, otherId, req.getId(), "Status Updated: " + req.getStatus().getLabel(),
                    "\"" + req.getProductName() + "\" was marked as " + req.getStatus().getLabel() + ".");
        }
        return toRequestDto(req, actorRole);
    }

    // ==================== PAYMENTS, DELIVERABLES, PORTFOLIO ====================

    public List<Map<String, Object>> listBrandPayments(Long brandId) {
        List<BphPromotionRequest> reqs = requestRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId);
        return collectMilestonesWithRequest(reqs);
    }

    public List<Map<String, Object>> listPhPayments(Long phId) {
        List<BphPromotionRequest> reqs = requestRepo.findByAcceptedProductionHouseIdOrderByUpdatedAtDescIdDesc(phId);
        return collectMilestonesWithRequest(reqs);
    }

    public List<Map<String, Object>> listPhPortfolio(Long phId) {
        return portfolioRepo.findByProductionHouseIdOrderByCompletedAtDescIdDesc(phId).stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", p.getId());
            m.put("requestId", p.getRequestId());
            m.put("brandName", p.getBrandName());
            m.put("productName", p.getProductName());
            m.put("platforms", parseJsonList(p.getPlatformsJson()));
            m.put("deliverables", parseJsonList(p.getDeliverablesJson()));
            m.put("finalFileUrl", p.getFinalFileUrl());
            m.put("completedAt", p.getCompletedAt());
            return m;
        }).toList();
    }

    private List<Map<String, Object>> collectMilestonesWithRequest(List<BphPromotionRequest> reqs) {
        if (reqs.isEmpty()) return List.of();
        Map<Long, BphPromotionRequest> map = new HashMap<>();
        List<Long> ids = new ArrayList<>();
        for (BphPromotionRequest r : reqs) {
            map.put(r.getId(), r);
            ids.add(r.getId());
        }
        return milestoneRepo.findByRequestIdInOrderByRequestIdDescSequenceNoAsc(ids).stream().map(ms -> {
            Map<String, Object> dto = toMilestoneDto(ms);
            BphPromotionRequest r = map.get(ms.getRequestId());
            if (r != null) {
                dto.put("productName", r.getProductName());
                dto.put("brandName", r.getBrandName());
                dto.put("productionHouseName", r.getAcceptedProductionHouseName());
                dto.put("requestStatus", r.getStatus().name());
                dto.put("requestStatusLabel", r.getStatus().getLabel());
            }
            return dto;
        }).toList();
    }

    // ==================== CHAT & NOTIFICATIONS ====================

    @Transactional
    public Map<String, Object> sendMessage(Long requestId, String senderRole, Long senderId, String senderName, String senderEmail, String body) {
        BphPromotionRequest req = requireRequest(requestId);
        enforceRequestReadAccess(req, senderRole, senderId);
        String text = requireNonBlank(body, "Message cannot be empty.");

        BphMessage msg = new BphMessage();
        msg.setRequestId(requestId);
        msg.setSenderRole(senderRole);
        msg.setSenderName(senderName);
        msg.setSenderEmail(senderEmail);
        msg.setBody(text);
        msg.setReadByBrand("BRAND".equals(senderRole));
        msg.setReadByPh("PRODUCTION_HOUSE".equals(senderRole));
        msg = messageRepo.save(msg);

        if ("BRAND".equals(senderRole) && req.getAcceptedProductionHouseId() != null) {
            notify("PRODUCTION_HOUSE", req.getAcceptedProductionHouseId(), req.getId(),
                    "New Message — " + req.getProductName(), senderName + ": " + truncate(text, 120));
        } else if ("PRODUCTION_HOUSE".equals(senderRole)) {
            notify("BRAND", req.getBrandId(), req.getId(),
                    "New Message — " + req.getProductName(), senderName + ": " + truncate(text, 120));
        }
        return toMessageDto(msg);
    }

    @Transactional
    public List<Map<String, Object>> getMessagesAndMarkRead(Long requestId, String viewerRole, Long viewerId) {
        BphPromotionRequest req = requireRequest(requestId);
        enforceRequestReadAccess(req, viewerRole, viewerId);
        List<BphMessage> msgs = messageRepo.findByRequestIdOrderByCreatedAtAscIdAsc(requestId);
        boolean changed = false;
        for (BphMessage m : msgs) {
            if ("BRAND".equals(viewerRole) && !m.isReadByBrand()) {
                m.setReadByBrand(true);
                changed = true;
            } else if ("PRODUCTION_HOUSE".equals(viewerRole) && !m.isReadByPh()) {
                m.setReadByPh(true);
                changed = true;
            }
        }
        if (changed) messageRepo.saveAll(msgs);
        return msgs.stream().map(this::toMessageDto).toList();
    }

    public List<Map<String, Object>> listNotifications(String role, Long recipientId) {
        return notificationRepo.findByRecipientRoleAndRecipientIdOrderByCreatedAtDescIdDesc(role, recipientId)
                .stream().map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("requestId", n.getRequestId());
                    m.put("title", n.getTitle());
                    m.put("body", n.getBody());
                    m.put("isRead", n.isRead());
                    m.put("createdAt", n.getCreatedAt());
                    return m;
                }).toList();
    }

    @Transactional
    public void markNotificationsRead(String role, Long recipientId) {
        List<BphNotification> list = notificationRepo.findByRecipientRoleAndRecipientIdOrderByCreatedAtDescIdDesc(role, recipientId);
        for (BphNotification n : list) n.setRead(true);
        notificationRepo.saveAll(list);
    }

    public Map<String, Object> getBrandSummary(Long brandId) {
        List<BphPromotionRequest> reqs = requestRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId);
        long proposals = proposalRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId).size();
        long pitches = pitchRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId).stream()
                .filter(p -> "SUBMITTED".equals(p.getStatus()) || "COUNTER_OFFERED".equals(p.getStatus())).count();
        long active = reqs.stream().filter(r -> r.getStatus().getStageIndex() >= BphRequestStatus.IN_NEGOTIATION.getStageIndex()
                && r.getStatus().getStageIndex() < BphRequestStatus.COMPLETED.getStageIndex()).count();
        long pendingAgr = reqs.stream().filter(r -> r.getAcceptedProductionHouseId() != null
                && !r.isAgreementAcceptedByBrand() && !r.getStatus().isTerminal()).count();
        long unreadNotifs = notificationRepo.countByRecipientRoleAndRecipientIdAndIsReadFalse("BRAND", brandId);
        long unreadMsgs = reqs.stream().mapToLong(r -> messageRepo.countByRequestIdAndReadByBrandFalseAndSenderRoleNot(r.getId(), "BRAND")).sum();
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("totalRequests", reqs.size());
        s.put("proposals", proposals);
        s.put("pendingPitches", pitches);
        s.put("activePromotions", active);
        s.put("pendingAgreements", pendingAgr);
        s.put("unreadNotifications", unreadNotifs);
        s.put("unreadMessages", unreadMsgs);
        return s;
    }

    public Map<String, Object> getPhSummary(Long phId) {
        List<BphPromotionRequest> assigned = requestRepo.findByAcceptedProductionHouseIdOrderByUpdatedAtDescIdDesc(phId);
        long openInvites = invitationRepo.findByProductionHouseIdOrderByCreatedAtDesc(phId).stream()
                .filter(i -> "INVITED".equals(i.getStatus())).count();
        long myPitches = pitchRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(phId).size();
        long myProposals = proposalRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(phId).size();
        long pendingAgr = assigned.stream().filter(r -> !r.isAgreementAcceptedByPh() && !r.getStatus().isTerminal()).count();
        long unreadNotifs = notificationRepo.countByRecipientRoleAndRecipientIdAndIsReadFalse("PRODUCTION_HOUSE", phId);
        long unreadMsgs = assigned.stream().mapToLong(r -> messageRepo.countByRequestIdAndReadByPhFalseAndSenderRoleNot(r.getId(), "PRODUCTION_HOUSE")).sum();
        Map<String, Object> s = new LinkedHashMap<>();
        s.put("openInvites", openInvites);
        s.put("myPitches", myPitches);
        s.put("myProposals", myProposals);
        s.put("activeWork", assigned.stream().filter(r -> !r.getStatus().isTerminal()).count());
        s.put("pendingAgreements", pendingAgr);
        s.put("unreadNotifications", unreadNotifs);
        s.put("unreadMessages", unreadMsgs);
        s.put("portfolioCount", portfolioRepo.findByProductionHouseIdOrderByCompletedAtDescIdDesc(phId).size());
        return s;
    }

    public List<Map<String, Object>> listPhActiveWork(Long phId, String status) {
        List<BphPromotionRequest> list = requestRepo.findByAcceptedProductionHouseIdOrderByUpdatedAtDescIdDesc(phId);
        return filterRequests(list, status, null, null, null, null, "PRODUCTION_HOUSE");
    }

    // ==================== INTERNAL HELPERS ====================

    private void applyRequestFields(BphPromotionRequest req, Map<String, Object> body) {
        if (body.containsKey("productImages")) req.setProductImagesJson(toJsonList(body.get("productImages")));
        if (body.containsKey("keyMessage")) req.setKeyMessage(str(body, "keyMessage"));
        if (body.containsKey("targetAudience")) req.setTargetAudience(str(body, "targetAudience"));
        if (body.containsKey("platforms")) req.setPlatformsJson(toJsonList(body.get("platforms")));
        if (body.containsKey("budgetMin")) req.setBudgetMin(parseDecimal(body.get("budgetMin")));
        if (body.containsKey("budgetMax")) req.setBudgetMax(parseDecimal(body.get("budgetMax")));
        if (body.containsKey("budgetRangeLabel")) {
            req.setBudgetRangeLabel(str(body, "budgetRangeLabel"));
        } else if (req.getBudgetMin() != null || req.getBudgetMax() != null) {
            req.setBudgetRangeLabel(buildBudgetLabel(req.getBudgetMin(), req.getBudgetMax()));
        }
        if (body.containsKey("deadline")) req.setDeadline(parseDate(body.get("deadline")));
        if (body.containsKey("deliverables")) req.setDeliverablesJson(toJsonList(body.get("deliverables")));
        if (body.containsKey("referenceLinks")) req.setReferenceLinksJson(toJsonList(body.get("referenceLinks")));
        if (body.containsKey("city")) req.setCity(str(body, "city"));
        if (body.containsKey("notes")) req.setNotes(str(body, "notes"));
    }

    private List<Map<String, Object>> filterRequests(List<BphPromotionRequest> list, String status, String platform,
                                                     String city, BigDecimal budgetMax, LocalDate deadlineBefore, String role) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (BphPromotionRequest r : list) {
            if (!matchesFilters(r, status, platform, city, budgetMax, deadlineBefore)) continue;
            out.add(toRequestDto(r, role));
        }
        return out;
    }

    private boolean matchesFilters(BphPromotionRequest r, String status, String platform, String city,
                                   BigDecimal budgetMax, LocalDate deadlineBefore) {
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            if (!r.getStatus().name().equalsIgnoreCase(status.trim())) return false;
        }
        if (platform != null && !platform.isBlank() && !"ALL".equalsIgnoreCase(platform)) {
            String p = platform.trim().toLowerCase();
            boolean found = parseJsonList(r.getPlatformsJson()).stream().anyMatch(x -> x.toLowerCase().contains(p));
            if (!found) return false;
        }
        if (city != null && !city.isBlank()) {
            if (!norm(r.getCity()).toLowerCase().contains(city.trim().toLowerCase())) return false;
        }
        if (budgetMax != null && r.getBudgetMin() != null && r.getBudgetMin().compareTo(budgetMax) > 0) {
            return false;
        }
        if (deadlineBefore != null && r.getDeadline() != null && r.getDeadline().isAfter(deadlineBefore)) {
            return false;
        }
        return true;
    }

    private BphPromotionRequest requireRequest(Long id) {
        return requestRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Promotion Request not found."));
    }

    private BphPromotionRequest requireBrandRequest(Long brandId, Long requestId) {
        BphPromotionRequest req = requireRequest(requestId);
        if (!Objects.equals(req.getBrandId(), brandId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this Promotion Request.");
        }
        return req;
    }

    private BphPromotionRequest requirePhAssignedRequest(Long phId, Long requestId) {
        BphPromotionRequest req = requireRequest(requestId);
        if (!Objects.equals(req.getAcceptedProductionHouseId(), phId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not assigned to this Promotion Request.");
        }
        return req;
    }

    private void enforceRequestReadAccess(BphPromotionRequest req, String role, Long viewerId) {
        if ("BRAND".equals(role)) {
            if (!Objects.equals(req.getBrandId(), viewerId)) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this Promotion Request.");
            }
            return;
        }
        boolean assigned = Objects.equals(req.getAcceptedProductionHouseId(), viewerId);
        boolean published = req.isMarketplacePublished();
        boolean invited = invitationRepo.findByRequestIdAndProductionHouseId(req.getId(), viewerId).isPresent();
        boolean proposed = proposalRepo.findByRequestIdAndProductionHouseId(req.getId(), viewerId).isPresent();
        if (!assigned && !published && !invited && !proposed) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have access to this Promotion Request.");
        }
    }

    private void recordBillingInvoice(Long brandId, String invoiceNumber, BigDecimal amount, String status) {
        if (brandId == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return;
        String invNo = firstNonBlank(invoiceNumber, "BPH-" + System.currentTimeMillis());
        PaymentInvoice inv = new PaymentInvoice();
        inv.setBrandId(brandId);
        inv.setInvoiceNumber(invNo);
        inv.setSubtotal(amount);
        inv.setGstAmount(BigDecimal.ZERO);
        inv.setTdsAmount(BigDecimal.ZERO);
        inv.setTotalAmount(amount);
        inv.setStatus(firstNonBlank(status, "PAID"));
        inv.setCreatedAt(LocalDateTime.now());
        invoiceRepo.save(inv);
    }

    private void notify(String role, Long recipientId, Long requestId, String title, String body) {
        if (recipientId == null) return;
        BphNotification n = new BphNotification();
        n.setRecipientRole(role);
        n.setRecipientId(recipientId);
        n.setRequestId(requestId);
        n.setTitle(title);
        n.setBody(body);
        notificationRepo.save(n);
    }

    private void addSystemMessage(Long requestId, String body) {
        BphMessage msg = new BphMessage();
        msg.setRequestId(requestId);
        msg.setSenderRole("SYSTEM");
        msg.setSenderName("System");
        msg.setBody(body);
        msg.setReadByBrand(true);
        msg.setReadByPh(true);
        messageRepo.save(msg);
    }

    // ==================== DTO MAPPERS ====================

    private Map<String, Object> toRequestDto(BphPromotionRequest r, String viewerRole) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("brandId", r.getBrandId());
        m.put("brandName", r.getBrandName());
        m.put("acceptedProductionHouseId", r.getAcceptedProductionHouseId());
        m.put("acceptedProductionHouseName", r.getAcceptedProductionHouseName());
        m.put("acceptedProposalId", r.getAcceptedProposalId());
        m.put("sourcePitchId", r.getSourcePitchId());
        m.put("initiatedBy", r.getInitiatedBy());
        m.put("status", r.getStatus().name());
        m.put("statusLabel", r.getStatus().getLabel());
        m.put("stageIndex", r.getStatus().getStageIndex());
        m.put("productName", r.getProductName());
        m.put("productImages", parseJsonList(r.getProductImagesJson()));
        m.put("keyMessage", r.getKeyMessage());
        m.put("targetAudience", r.getTargetAudience());
        m.put("platforms", parseJsonList(r.getPlatformsJson()));
        m.put("budgetMin", r.getBudgetMin());
        m.put("budgetMax", r.getBudgetMax());
        m.put("budgetRangeLabel", firstNonBlank(r.getBudgetRangeLabel(), buildBudgetLabel(r.getBudgetMin(), r.getBudgetMax())));
        m.put("deadline", r.getDeadline());
        m.put("deliverables", parseJsonList(r.getDeliverablesJson()));
        m.put("referenceLinks", parseJsonList(r.getReferenceLinksJson()));
        m.put("city", r.getCity());
        m.put("notes", r.getNotes());
        m.put("marketplacePublished", r.isMarketplacePublished());
        m.put("agreedAmount", r.getAgreedAmount());
        m.put("agreementAcceptedByBrand", r.isAgreementAcceptedByBrand());
        m.put("agreementAcceptedByPh", r.isAgreementAcceptedByPh());
        m.put("agreementSignedAt", r.getAgreementSignedAt());
        m.put("advancePaidAt", r.getAdvancePaidAt());
        m.put("completedAt", r.getCompletedAt());
        m.put("disputeReason", r.getDisputeReason());
        m.put("cancelReason", r.getCancelReason());
        m.put("proposalCount", proposalRepo.findByRequestIdOrderByCreatedAtDescIdDesc(r.getId()).size());
        m.put("unreadCount", "BRAND".equals(viewerRole)
                ? messageRepo.countByRequestIdAndReadByBrandFalseAndSenderRoleNot(r.getId(), "BRAND")
                : messageRepo.countByRequestIdAndReadByPhFalseAndSenderRoleNot(r.getId(), "PRODUCTION_HOUSE"));
        m.put("createdAt", r.getCreatedAt());
        m.put("updatedAt", r.getUpdatedAt());
        return m;
    }

    private Map<String, Object> toInvitationDto(BphInvitation i) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("requestId", i.getRequestId());
        m.put("brandId", i.getBrandId());
        m.put("productionHouseId", i.getProductionHouseId());
        m.put("productionHouseName", i.getProductionHouseName());
        m.put("message", i.getMessage());
        m.put("status", i.getStatus());
        m.put("createdAt", i.getCreatedAt());
        return m;
    }

    private Map<String, Object> toPitchDto(BphPitch p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("brandId", p.getBrandId());
        m.put("brandName", p.getBrandName());
        m.put("productionHouseId", p.getProductionHouseId());
        m.put("productionHouseName", p.getProductionHouseName());
        m.put("productName", p.getProductName());
        m.put("keyMessage", p.getKeyMessage());
        m.put("targetAudience", p.getTargetAudience());
        m.put("platforms", parseJsonList(p.getPlatformsJson()));
        m.put("deliverables", parseJsonList(p.getDeliverablesJson()));
        m.put("proposedBudget", p.getProposedBudget());
        m.put("city", p.getCity());
        m.put("targetDeadline", p.getTargetDeadline());
        m.put("timeline", p.getTimeline());
        m.put("conceptDescription", p.getConceptDescription());
        m.put("pastWorkLinks", parseJsonList(p.getPastWorkLinksJson()));
        m.put("revisionsIncluded", p.getRevisionsIncluded());
        m.put("notes", p.getNotes());
        m.put("counterOfferBudget", p.getCounterOfferBudget());
        m.put("counterOfferNotes", p.getCounterOfferNotes());
        m.put("status", p.getStatus());
        m.put("convertedRequestId", p.getConvertedRequestId());
        m.put("createdAt", p.getCreatedAt());
        m.put("updatedAt", p.getUpdatedAt());
        return m;
    }

    private Map<String, Object> toProposalDto(BphProposal p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("requestId", p.getRequestId());
        m.put("brandId", p.getBrandId());
        m.put("productionHouseId", p.getProductionHouseId());
        m.put("productionHouseName", p.getProductionHouseName());
        m.put("conceptDescription", p.getConceptDescription());
        m.put("quotation", p.getQuotation());
        m.put("timeline", p.getTimeline());
        m.put("teamDetails", p.getTeamDetails());
        m.put("pastWorkLinks", parseJsonList(p.getPastWorkLinksJson()));
        m.put("revisionsIncluded", p.getRevisionsIncluded());
        m.put("validityDate", p.getValidityDate());
        m.put("counterQuotation", p.getCounterQuotation());
        m.put("counterNote", p.getCounterNote());
        m.put("shortlisted", p.isShortlisted());
        m.put("status", p.getStatus());
        m.put("createdAt", p.getCreatedAt());
        m.put("updatedAt", p.getUpdatedAt());
        return m;
    }

    private Map<String, Object> enrichAgreementDto(BphAgreement a) {
        Map<String, Object> m = toAgreementDto(a);
        requestRepo.findById(a.getRequestId()).ifPresent(r -> {
            m.put("productName", r.getProductName());
            m.put("brandName", r.getBrandName());
            m.put("productionHouseName", r.getAcceptedProductionHouseName());
            m.put("requestStatus", r.getStatus().name());
            m.put("requestStatusLabel", r.getStatus().getLabel());
        });
        return m;
    }

    private Map<String, Object> toAgreementDto(BphAgreement a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("requestId", a.getRequestId());
        m.put("version", a.getVersion());
        m.put("currentVersion", a.isCurrentVersion());
        m.put("status", a.getStatus());
        m.put("totalPrice", a.getTotalPrice());
        m.put("revisionsIncluded", a.getRevisionsIncluded());
        m.put("brandAndPhDetails", a.getBrandAndPhDetails());
        m.put("deliverablesAndSpecs", a.getDeliverablesAndSpecs());
        m.put("timelineAndMilestones", a.getTimelineAndMilestones());
        m.put("priceAndPaymentSchedule", a.getPriceAndPaymentSchedule());
        m.put("revisionTerms", a.getRevisionTerms());
        m.put("usageRightsOwnershipTerritory", a.getUsageRightsOwnershipTerritory());
        m.put("cancellationDelayRefundTerms", a.getCancellationDelayRefundTerms());
        m.put("disputeHandlingTerms", a.getDisputeHandlingTerms());
        m.put("changeSummary", a.getChangeSummary());
        m.put("brandAccepted", a.isBrandAccepted());
        m.put("brandAcceptedAt", a.getBrandAcceptedAt() != null ? a.getBrandAcceptedAt().format(DT_FMT) : null);
        m.put("brandAcceptedBy", a.getBrandAcceptedBy());
        m.put("brandSignatureName", a.getBrandSignatureName());
        m.put("brandSignatureData", a.getBrandSignatureData());
        m.put("phAccepted", a.isPhAccepted());
        m.put("phAcceptedAt", a.getPhAcceptedAt() != null ? a.getPhAcceptedAt().format(DT_FMT) : null);
        m.put("phAcceptedBy", a.getPhAcceptedBy());
        m.put("phSignatureName", a.getPhSignatureName());
        m.put("phSignatureData", a.getPhSignatureData());
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().format(DT_FMT) : null);
        return m;
    }

    private Map<String, Object> toMilestoneDto(BphMilestone ms) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", ms.getId());
        m.put("requestId", ms.getRequestId());
        m.put("sequenceNo", ms.getSequenceNo());
        m.put("title", ms.getTitle());
        m.put("description", ms.getDescription());
        m.put("amount", ms.getAmount());
        m.put("percentage", ms.getPercentage());
        m.put("dueDate", ms.getDueDate());
        m.put("status", ms.getStatus());
        m.put("advanceMilestone", ms.isAdvanceMilestone());
        m.put("draftUrl", ms.getDraftUrl());
        m.put("draftNotes", ms.getDraftNotes());
        m.put("draftSubmittedAt", ms.getDraftSubmittedAt());
        m.put("finalFileUrl", ms.getFinalFileUrl());
        m.put("finalNotes", ms.getFinalNotes());
        m.put("finalSubmittedAt", ms.getFinalSubmittedAt());
        m.put("brandFeedback", ms.getBrandFeedback());
        m.put("revisionCount", ms.getRevisionCount());
        m.put("approvedAt", ms.getApprovedAt());
        m.put("paymentReleasedAt", ms.getPaymentReleasedAt());
        m.put("paymentRef", ms.getPaymentRef());
        return m;
    }

    private Map<String, Object> toMessageDto(BphMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("requestId", msg.getRequestId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderName", msg.getSenderName());
        m.put("body", msg.getBody());
        m.put("createdAt", msg.getCreatedAt());
        return m;
    }

    private Map<String, Object> toReviewDto(BphReview r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("requestId", r.getRequestId());
        m.put("reviewerRole", r.getReviewerRole());
        m.put("revieweeRole", r.getRevieweeRole());
        m.put("rating", r.getRating());
        m.put("comment", r.getComment());
        m.put("createdAt", r.getCreatedAt());
        return m;
    }

    // ==================== PRIMITIVE PARSING ====================

    private String toJsonList(Object raw) {
        List<String> list = new ArrayList<>();
        if (raw instanceof Collection<?> col) {
            for (Object o : col) {
                if (o != null && !o.toString().isBlank()) list.add(o.toString().trim());
            }
        } else if (raw instanceof String s && !s.isBlank()) {
            for (String part : s.split("[,\\n]+")) {
                if (!part.isBlank()) list.add(part.trim());
            }
        }
        try {
            return MAPPER.writeValueAsString(list);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return MAPPER.readValue(json, LIST_STRING);
        } catch (Exception e) {
            return List.of();
        }
    }

    private String buildBudgetLabel(BigDecimal min, BigDecimal max) {
        if (min != null && max != null) return formatMoney(min) + " – " + formatMoney(max);
        if (min != null) return "From " + formatMoney(min);
        if (max != null) return "Up to " + formatMoney(max);
        return "Open budget";
    }

    private String formatMoney(BigDecimal amt) {
        if (amt == null) return "₹0";
        return "₹" + amt.setScale(0, RoundingMode.HALF_UP).toPlainString();
    }

    private String requireText(Map<String, Object> body, String key, String err) {
        String v = str(body, key);
        if (v.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err);
        return v;
    }

    private String requireNonBlank(String v, String err) {
        if (v == null || v.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err);
        return v.trim();
    }

    private String str(Map<String, Object> body, String key) {
        if (body == null) return "";
        Object v = body.get(key);
        return v == null ? "" : v.toString().trim();
    }

    private String norm(String s) {
        return s == null ? "" : s.trim();
    }

    private String firstNonBlank(String... values) {
        for (String v : values) {
            if (v != null && !v.isBlank()) return v.trim();
        }
        return "";
    }

    private String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }

    private boolean bool(Object v) {
        if (v instanceof Boolean b) return b;
        return v != null && "true".equalsIgnoreCase(v.toString().trim());
    }

    private BigDecimal parseDecimal(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        try {
            return new BigDecimal(v.toString().replaceAll("[^0-9.]", ""));
        } catch (Exception e) {
            return null;
        }
    }

    private Long parseLong(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        try {
            return Long.parseLong(v.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }

    private Integer parseInt(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        try {
            return Integer.parseInt(v.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }

    private LocalDate parseDate(Object v) {
        if (v == null || v.toString().isBlank()) return null;
        try {
            return LocalDate.parse(v.toString().trim());
        } catch (Exception e) {
            return null;
        }
    }
}
