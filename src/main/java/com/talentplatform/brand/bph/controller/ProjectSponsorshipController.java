package com.talentplatform.brand.bph.controller;

import com.example.demo.model.ProductionHouse;
import com.example.demo.model.ProductionProject;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserRole;
import com.example.demo.repository.ProductionProjectRepository;
import com.example.demo.service.ProductionHouseVerificationService;
import com.example.demo.service.SessionAuthService;
import com.talentplatform.brand.bph.model.ProjectSponsorshipOffer;
import com.talentplatform.brand.bph.repository.ProjectSponsorshipOfferRepository;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.repository.BrandProfileRepository;
import com.talentplatform.brand.service.WorkspaceAccessService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@RestController
public class ProjectSponsorshipController {

    private final ProductionProjectRepository projectRepo;
    private final ProjectSponsorshipOfferRepository offerRepo;
    private final BrandProfileRepository brandRepo;
    private final WorkspaceAccessService accessService;
    private final SessionAuthService sessionAuthService;
    private final ProductionHouseVerificationService verificationService;

    public ProjectSponsorshipController(
            ProductionProjectRepository projectRepo,
            ProjectSponsorshipOfferRepository offerRepo,
            BrandProfileRepository brandRepo,
            WorkspaceAccessService accessService,
            SessionAuthService sessionAuthService,
            ProductionHouseVerificationService verificationService
    ) {
        this.projectRepo = projectRepo;
        this.offerRepo = offerRepo;
        this.brandRepo = brandRepo;
        this.accessService = accessService;
        this.sessionAuthService = sessionAuthService;
        this.verificationService = verificationService;
    }

    // ==================== BRAND ENDPOINTS ====================

    @GetMapping("/api/v1/brand/{brandId}/bph/production-projects")
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProjectsForBrand(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        Long bid = m.brand().getId();
        List<ProjectSponsorshipOffer> myOffers = offerRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(bid);
        Map<Long, ProjectSponsorshipOffer> latestByProject = new HashMap<>();
        for (ProjectSponsorshipOffer o : myOffers) {
            latestByProject.putIfAbsent(o.getProjectId(), o);
        }

        List<Map<String, Object>> out = new ArrayList<>();
        for (ProductionProject p : projectRepo.findAll()) {
            boolean published = p.isOpenForBrandSponsorship();
            boolean pitchedToMe = Objects.equals(p.getPitchedBrandId(), bid) || latestByProject.containsKey(p.getId());
            if (!published && !pitchedToMe) continue;
            Map<String, Object> dto = new LinkedHashMap<>();
            dto.put("id", p.getId());
            dto.put("projectTitle", p.getProjectTitle());
            dto.put("projectType", p.getProjectType());
            dto.put("genre", p.getGenre());
            dto.put("projectLanguage", p.getProjectLanguage());
            dto.put("productionStage", p.getProductionStage());
            dto.put("expectedTimeline", p.getExpectedTimeline());
            dto.put("logline", p.getLogline());
            dto.put("posterUrl", p.getPosterUrl());
            dto.put("productionHouseId", p.getProductionHouse() != null ? p.getProductionHouse().getId() : null);
            dto.put("productionHouseName", p.getProductionHouse() != null ? p.getProductionHouse().getCompanyName() : "Production House");
            dto.put("openForBrandSponsorship", published);
            dto.put("pitchedToBrand", Objects.equals(p.getPitchedBrandId(), bid));
            dto.put("sponsorshipTier", p.getSponsorshipTier() != null && !p.getSponsorshipTier().isBlank() ? p.getSponsorshipTier() : "Associate Sponsor");
            dto.put("sponsorshipTargetBudget", p.getSponsorshipTargetBudget());
            dto.put("productPlacementOpportunity", p.getProductPlacementOpportunity());
            ProjectSponsorshipOffer existing = latestByProject.get(p.getId());
            if (existing != null) {
                dto.put("offerId", existing.getId());
                dto.put("offerStatus", existing.getStatus());
                dto.put("offerAmount", existing.getOfferedAmount());
                dto.put("offerInitiatedBy", existing.getInitiatedBy());
                dto.put("offerBrief", existing.getPromotionBrief());
            } else {
                dto.put("offerStatus", "NONE");
            }
            out.add(dto);
        }
        return out;
    }

    @GetMapping("/api/v1/brand/{brandId}/bph/sponsorship-offers")
    public List<Map<String, Object>> listBrandSponsorshipOffers(
            @PathVariable("brandId") Long brandId,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        return offerRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(m.brand().getId()).stream().map(this::toOfferDto).toList();
    }

    @PostMapping("/api/v1/brand/{brandId}/bph/production-projects/{projectId}/offer")
    @Transactional
    public ResponseEntity<Map<String, Object>> brandOfferSponsorship(
            @PathVariable("brandId") Long brandId,
            @PathVariable("projectId") Long projectId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        BrandProfile brand = m.brand();
        ProductionProject p = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));

        BigDecimal amt = parseDecimal(body.get("offeredAmount"));
        if (amt == null || amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid sponsorship amount.");
        }
        String brief = str(body.get("promotionBrief"));
        String tier = nonBlank(str(body.get("sponsorshipTier")), nonBlank(p.getSponsorshipTier(), "Associate Sponsor"));

        ProjectSponsorshipOffer offer = new ProjectSponsorshipOffer();
        offer.setProjectId(p.getId());
        offer.setProjectTitle(p.getProjectTitle());
        offer.setProductionHouseId(p.getProductionHouse().getId());
        offer.setProductionHouseName(p.getProductionHouse().getCompanyName());
        offer.setBrandId(brand.getId());
        offer.setBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        offer.setSponsorshipTier(tier);
        offer.setOfferedAmount(amt);
        offer.setPromotionBrief(brief);
        offer.setInitiatedBy("BRAND");
        offer.setStatus("PENDING");
        offer = offerRepo.save(offer);
        return ResponseEntity.status(HttpStatus.CREATED).body(toOfferDto(offer));
    }

    @PostMapping("/api/v1/brand/{brandId}/bph/sponsorship-offers/{offerId}/{action}")
    @Transactional
    public Map<String, Object> brandRespondOffer(
            @PathVariable("brandId") Long brandId,
            @PathVariable("offerId") Long offerId,
            @PathVariable("action") String action,
            HttpServletRequest req
    ) {
        var m = accessService.requireAccess(req, brandId);
        ProjectSponsorshipOffer offer = offerRepo.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship offer not found."));
        if (!Objects.equals(offer.getBrandId(), m.brand().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this offer.");
        }
        offer.setStatus(normalizeAction(action));
        offer.setUpdatedAt(LocalDateTime.now());
        return toOfferDto(offerRepo.save(offer));
    }

    // ==================== PRODUCTION HOUSE ENDPOINTS ====================

    private ProductionHouse requirePh(HttpServletRequest req) {
        UserAccount user = sessionAuthService.requireUser(req, UserRole.PRODUCTION_HOUSE);
        return verificationService.requireForUser(user);
    }

    @GetMapping("/api/production-house/bph/sponsorship-offers")
    public List<Map<String, Object>> listPhSponsorshipOffers(HttpServletRequest req) {
        ProductionHouse ph = requirePh(req);
        return offerRepo.findByProductionHouseIdOrderByUpdatedAtDescIdDesc(ph.getId()).stream().map(this::toOfferDto).toList();
    }

    @PostMapping("/api/production-house/bph/projects/{projectId}/pitch-brand")
    @Transactional
    public ResponseEntity<Map<String, Object>> phPitchProjectToBrand(
            @PathVariable("projectId") Long projectId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        ProductionProject p = projectRepo.findByIdAndProductionHouseId(projectId, ph.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Production project not found."));

        Long brandId = parseLong(body.get("brandId"));
        if (brandId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please select a brand to pitch.");
        }
        BrandProfile brand = brandRepo.findById(brandId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Brand not found."));

        BigDecimal target = parseDecimal(body.get("offeredAmount"));
        if (target == null) target = p.getSponsorshipTargetBudget();
        String tier = nonBlank(str(body.get("sponsorshipTier")), nonBlank(p.getSponsorshipTier(), "Associate Sponsor"));
        String brief = nonBlank(str(body.get("promotionBrief")), nonBlank(p.getProductPlacementOpportunity(), p.getLogline()));

        p.setPitchedBrandId(brand.getId());
        p.setPitchedBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        if (p.getSponsorshipTier() == null || p.getSponsorshipTier().isBlank()) p.setSponsorshipTier(tier);
        if (p.getSponsorshipTargetBudget() == null && target != null) p.setSponsorshipTargetBudget(target);
        projectRepo.save(p);

        ProjectSponsorshipOffer offer = new ProjectSponsorshipOffer();
        offer.setProjectId(p.getId());
        offer.setProjectTitle(p.getProjectTitle());
        offer.setProductionHouseId(ph.getId());
        offer.setProductionHouseName(ph.getCompanyName());
        offer.setBrandId(brand.getId());
        offer.setBrandName(nonBlank(brand.getBrandName(), "Brand #" + brand.getId()));
        offer.setSponsorshipTier(tier);
        offer.setOfferedAmount(target != null ? target : BigDecimal.ZERO);
        offer.setPromotionBrief(brief);
        offer.setInitiatedBy("PRODUCTION_HOUSE");
        offer.setStatus("PENDING");
        offer = offerRepo.save(offer);
        return ResponseEntity.status(HttpStatus.CREATED).body(toOfferDto(offer));
    }

    @PostMapping("/api/production-house/bph/sponsorship-offers/{offerId}/{action}")
    @Transactional
    public Map<String, Object> phRespondOffer(
            @PathVariable("offerId") Long offerId,
            @PathVariable("action") String action,
            HttpServletRequest req
    ) {
        ProductionHouse ph = requirePh(req);
        ProjectSponsorshipOffer offer = offerRepo.findById(offerId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sponsorship offer not found."));
        if (!Objects.equals(offer.getProductionHouseId(), ph.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this offer.");
        }
        offer.setStatus(normalizeAction(action));
        offer.setUpdatedAt(LocalDateTime.now());
        return toOfferDto(offerRepo.save(offer));
    }

    private String normalizeAction(String action) {
        String a = str(action).toUpperCase();
        if ("ACCEPT".equals(a)) return "ACCEPTED";
        if ("DECLINE".equals(a)) return "DECLINED";
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Action must be ACCEPT or DECLINE.");
    }

    private Map<String, Object> toOfferDto(ProjectSponsorshipOffer o) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("projectId", o.getProjectId());
        m.put("projectTitle", o.getProjectTitle());
        m.put("productionHouseId", o.getProductionHouseId());
        m.put("productionHouseName", o.getProductionHouseName());
        m.put("brandId", o.getBrandId());
        m.put("brandName", o.getBrandName());
        m.put("sponsorshipTier", o.getSponsorshipTier());
        m.put("offeredAmount", o.getOfferedAmount());
        m.put("promotionBrief", o.getPromotionBrief());
        m.put("initiatedBy", o.getInitiatedBy());
        m.put("status", o.getStatus());
        m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : "");
        m.put("updatedAt", o.getUpdatedAt() != null ? o.getUpdatedAt().toString() : "");
        return m;
    }

    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String nonBlank(String v, String fb) { return (v != null && !v.isBlank()) ? v : fb; }
    private static Long parseLong(Object o) {
        if (o == null || str(o).isBlank()) return null;
        try { return Long.parseLong(str(o)); } catch (Exception e) { return null; }
    }
    private static BigDecimal parseDecimal(Object o) {
        if (o == null || str(o).isBlank()) return null;
        try { return new BigDecimal(str(o).replaceAll("[^0-9.]", "")); } catch (Exception e) { return null; }
    }
}
