package com.talentplatform.brand.onsite.service;

import com.example.demo.model.UserAccount;
import com.talentplatform.brand.model.BrandProfile;
import com.talentplatform.brand.model.PaymentInvoice;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.onsite.model.*;
import com.talentplatform.brand.onsite.repository.*;
import com.talentplatform.brand.repository.PaymentInvoiceRepository;
import com.talentplatform.brand.repository.TalentProfileRepository;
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
public class OnsiteProjectService {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final TypeReference<List<String>> LIST_STRING = new TypeReference<>() {};
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, hh:mm a");

    private final OnsiteProjectRepository projectRepo;
    private final OnsiteInvitationRepository invitationRepo;
    private final OnsiteAgreementRepository agreementRepo;
    private final OnsiteSubmissionRepository submissionRepo;
    private final OnsitePaymentRepository paymentRepo;
    private final OnsiteMessageRepository messageRepo;
    private final OnsiteReviewRepository reviewRepo;
    private final TalentProfileRepository talentRepo;
    private final PaymentInvoiceRepository invoiceRepo;

    public OnsiteProjectService(
            OnsiteProjectRepository projectRepo,
            OnsiteInvitationRepository invitationRepo,
            OnsiteAgreementRepository agreementRepo,
            OnsiteSubmissionRepository submissionRepo,
            OnsitePaymentRepository paymentRepo,
            OnsiteMessageRepository messageRepo,
            OnsiteReviewRepository reviewRepo,
            TalentProfileRepository talentRepo,
            PaymentInvoiceRepository invoiceRepo
    ) {
        this.projectRepo = projectRepo;
        this.invitationRepo = invitationRepo;
        this.agreementRepo = agreementRepo;
        this.submissionRepo = submissionRepo;
        this.paymentRepo = paymentRepo;
        this.messageRepo = messageRepo;
        this.reviewRepo = reviewRepo;
        this.talentRepo = talentRepo;
        this.invoiceRepo = invoiceRepo;
    }

    // ==================== BRAND: PROJECTS ====================

    @Transactional
    public Map<String, Object> createProject(BrandProfile brand, Map<String, Object> body) {
        String name = requireNonBlank(str(body, "projectName"), "Project name is required.");
        OnsiteProject p = new OnsiteProject();
        p.setBrandId(brand.getId());
        p.setBrandName(firstNonBlank(str(body, "brandName"), brand.getBrandName(), "Brand #" + brand.getId()));
        p.setProjectName(name);
        applyProjectFields(p, body);
        boolean publish = bool(body.get("publish"));
        p.setStatus(publish ? OnsiteProjectStatus.OPEN_FOR_INVITES : OnsiteProjectStatus.DRAFT);
        p = projectRepo.save(p);
        return toProjectDto(p);
    }

    @Transactional
    public Map<String, Object> updateProject(BrandProfile brand, Long projectId, Map<String, Object> body) {
        OnsiteProject p = requireBrandProject(brand.getId(), projectId);
        if (body.containsKey("projectName") && !str(body, "projectName").isBlank()) {
            p.setProjectName(str(body, "projectName"));
        }
        applyProjectFields(p, body);
        if (bool(body.get("publish")) && p.getStatus() == OnsiteProjectStatus.DRAFT) {
            p.setStatus(OnsiteProjectStatus.OPEN_FOR_INVITES);
        }
        return toProjectDto(projectRepo.save(p));
    }

    @Transactional
    public Map<String, Object> duplicateProject(BrandProfile brand, Long projectId) {
        OnsiteProject src = requireBrandProject(brand.getId(), projectId);
        OnsiteProject copy = new OnsiteProject();
        copy.setBrandId(brand.getId());
        copy.setBrandName(src.getBrandName());
        copy.setProjectName(src.getProjectName() + " (Copy)");
        copy.setBrandProduct(src.getBrandProduct());
        copy.setObjective(src.getObjective());
        copy.setBrief(src.getBrief());
        copy.setProjectType(src.getProjectType());
        copy.setShootCity(src.getShootCity());
        copy.setVenueAddress(src.getVenueAddress());
        copy.setShootDate(src.getShootDate());
        copy.setShootEndDate(src.getShootEndDate());
        copy.setTimeSlot(src.getTimeSlot());
        copy.setShootDuration(src.getShootDuration());
        copy.setShootDays(src.getShootDays());
        copy.setPlatformsJson(src.getPlatformsJson());
        copy.setDeliverablesJson(src.getDeliverablesJson());
        copy.setBudgetPerInfluencer(src.getBudgetPerInfluencer());
        copy.setTotalBudget(src.getTotalBudget());
        copy.setTravelStayCovered(src.isTravelStayCovered());
        copy.setTravelAllowance(src.getTravelAllowance());
        copy.setWardrobeMakeupProvided(src.isWardrobeMakeupProvided());
        copy.setReportingTime(src.getReportingTime());
        copy.setContactPerson(src.getContactPerson());
        copy.setContactPhone(src.getContactPhone());
        copy.setInviteDeadline(src.getInviteDeadline());
        copy.setCategoriesJson(src.getCategoriesJson());
        copy.setGenderRequirementJson(src.getGenderRequirementJson());
        copy.setFollowerMin(src.getFollowerMin());
        copy.setFollowerMax(src.getFollowerMax());
        copy.setLanguagesJson(src.getLanguagesJson());
        copy.setNotes(src.getNotes());
        copy.setReferenceLinksJson(src.getReferenceLinksJson());
        copy.setCoverImageUrl(src.getCoverImageUrl());
        copy.setBrandLogoUrl(src.getBrandLogoUrl());
        copy.setStatus(OnsiteProjectStatus.DRAFT);
        return toProjectDto(projectRepo.save(copy));
    }

    @Transactional
    public Map<String, Object> archiveProject(BrandProfile brand, Long projectId) {
        OnsiteProject p = requireBrandProject(brand.getId(), projectId);
        p.setArchived(true);
        return toProjectDto(projectRepo.save(p));
    }

    @Transactional
    public Map<String, Object> rescheduleProject(BrandProfile brand, Long projectId, LocalDate newDate, String newTimeSlot) {
        OnsiteProject p = requireBrandProject(brand.getId(), projectId);
        if (newDate != null) p.setShootDate(newDate);
        if (newTimeSlot != null && !newTimeSlot.isBlank()) p.setTimeSlot(newTimeSlot.trim());
        projectRepo.save(p);
        addMessage(p.getId(), null, "SYSTEM", "System",
                "Shoot rescheduled to " + p.getShootDate() + (p.getTimeSlot() != null ? " (" + p.getTimeSlot() + ")" : "") + ". All accepted team members notified.", true);
        return toProjectDto(p);
    }

    public List<Map<String, Object>> listBrandProjects(Long brandId, boolean includeArchived) {
        List<OnsiteProject> list = includeArchived
                ? projectRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId)
                : projectRepo.findByBrandIdAndArchivedFalseOrderByUpdatedAtDescIdDesc(brandId);
        return list.stream().map(this::toProjectDto).toList();
    }

    // ==================== INFLUENCER DISCOVERY & FILTERING ====================

    public List<Map<String, Object>> searchInfluencers(
            Long projectId, String q, String categories, String genders, String city,
            Long followerMin, Long followerMax, BigDecimal minEngagement, String language,
            boolean verifiedOnly, BigDecimal priceMax, Double minRating, String sortBy
    ) {
        Set<String> catSet = csvLowerSet(categories);
        Set<String> genSet = csvLowerSet(genders);
        String qL = norm(q).toLowerCase();
        String cityL = norm(city).toLowerCase();
        String langL = norm(language).toLowerCase();

        Set<Long> alreadyInvited = new HashSet<>();
        if (projectId != null) {
            for (OnsiteInvitation inv : invitationRepo.findByProjectIdOrderByCreatedAtDescIdDesc(projectId)) {
                if (!"WITHDRAWN".equals(inv.getStatus())) alreadyInvited.add(inv.getTalentId());
            }
        }

        List<TalentProfile> matches = new ArrayList<>();
        for (TalentProfile t : talentRepo.findAll()) {
            if (!qL.isEmpty()) {
                String blob = (norm(t.getFullName()) + " " + norm(t.getCategory()) + " " + norm(t.getSpecialty()) + " " + norm(t.getCity())).toLowerCase();
                if (!blob.contains(qL)) continue;
            }
            if (!catSet.isEmpty() && catSet.stream().noneMatch(c -> (norm(t.getCategory()) + " " + norm(t.getSpecialty())).toLowerCase().contains(c))) continue;
            if (!genSet.isEmpty() && genSet.stream().noneMatch(g -> norm(t.getGender()).toLowerCase().equals(g))) continue;
            if (!cityL.isEmpty() && !norm(t.getCity()).toLowerCase().contains(cityL)) continue;
            if (followerMin != null && (t.getFollowerCount() == null || t.getFollowerCount() < followerMin)) continue;
            if (followerMax != null && t.getFollowerCount() != null && t.getFollowerCount() > followerMax) continue;
            if (minEngagement != null && (t.getEngagementRate() == null || t.getEngagementRate().compareTo(minEngagement) < 0)) continue;
            if (!langL.isEmpty() && !norm(t.getLanguages()).toLowerCase().contains(langL)) continue;
            if (verifiedOnly && !t.isVerified()) continue;
            if (priceMax != null && t.getBaseRate() != null && t.getBaseRate().compareTo(priceMax) > 0) continue;
            if (minRating != null && (t.getAverageRating() == null || t.getAverageRating() < minRating)) continue;
            matches.add(t);
        }

        String sort = norm(sortBy).toUpperCase();
        Comparator<TalentProfile> cmp = switch (sort) {
            case "ENGAGEMENT" -> Comparator.comparing(t -> t.getEngagementRate() != null ? t.getEngagementRate() : BigDecimal.ZERO, Comparator.reverseOrder());
            case "RATING" -> Comparator.comparing(t -> t.getAverageRating() != null ? t.getAverageRating() : 0.0, Comparator.reverseOrder());
            case "PRICE_LOW" -> Comparator.comparing(t -> t.getBaseRate() != null ? t.getBaseRate() : BigDecimal.ZERO);
            case "PRICE_HIGH" -> Comparator.comparing(t -> t.getBaseRate() != null ? t.getBaseRate() : BigDecimal.ZERO, Comparator.reverseOrder());
            default -> Comparator.comparing(t -> t.getFollowerCount() != null ? t.getFollowerCount() : 0L, Comparator.reverseOrder());
        };
        matches.sort(cmp);

        return matches.stream().map(t -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", t.getId());
            m.put("fullName", t.getFullName());
            m.put("accountEmail", t.getAccountEmail());
            m.put("category", t.getCategory());
            m.put("specialty", t.getSpecialty());
            m.put("gender", t.getGender());
            m.put("city", t.getCity());
            m.put("languages", t.getLanguages());
            m.put("baseRate", t.getBaseRate());
            m.put("engagementRate", t.getEngagementRate());
            m.put("followerCount", t.getFollowerCount());
            m.put("averageRating", t.getAverageRating());
            m.put("totalReviews", t.getTotalReviews());
            m.put("verified", t.isVerified());
            m.put("photoUrl", t.getPhotoUrl());
            m.put("alreadyInvited", alreadyInvited.contains(t.getId()));
            m.put("travelReady", true);
            m.put("availableOnShootDate", true);
            return m;
        }).toList();
    }

    // ==================== BULK INVITATIONS ====================

    @Transactional
    public Map<String, Object> bulkInvite(BrandProfile brand, Long projectId, Map<String, Object> body) {
        OnsiteProject p = requireBrandProject(brand.getId(), projectId);
        List<Long> talentIds = parseLongList(body.get("talentIds"));
        if (talentIds.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one influencer to invite.");

        String customMessage = str(body, "customMessage");
        LocalDate expiresAt = parseDate(body.get("expiresAt"));
        if (expiresAt == null) expiresAt = p.getInviteDeadline();
        LocalDateTime scheduledFor = null;
        if (!str(body, "scheduledFor").isBlank()) {
            try { scheduledFor = LocalDateTime.parse(str(body, "scheduledFor")); } catch (Exception ignored) {}
        }

        int created = 0;
        int skipped = 0;
        Map<String, Integer> byGender = new LinkedHashMap<>();
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        Map<String, Integer> byCity = new LinkedHashMap<>();

        for (Long tid : talentIds) {
            Optional<TalentProfile> tOpt = talentRepo.findById(tid);
            if (tOpt.isEmpty()) continue;
            TalentProfile t = tOpt.get();

            Optional<OnsiteInvitation> dup = invitationRepo.findByProjectIdAndTalentId(projectId, tid);
            if (dup.isPresent() && !"WITHDRAWN".equals(dup.get().getStatus())) {
                skipped++;
                continue;
            }

            OnsiteInvitation inv = dup.orElseGet(OnsiteInvitation::new);
            inv.setProjectId(p.getId());
            inv.setBrandId(brand.getId());
            inv.setTalentId(t.getId());
            inv.setTalentName(t.getFullName());
            inv.setTalentEmail(t.getAccountEmail());
            inv.setTalentCategory(t.getCategory());
            inv.setTalentGender(t.getGender());
            inv.setTalentCity(t.getCity());
            inv.setTalentFollowers(t.getFollowerCount() != null ? t.getFollowerCount() : 0L);
            inv.setOfferedBudget(p.getBudgetPerInfluencer() != null ? p.getBudgetPerInfluencer() : BigDecimal.ZERO);
            inv.setTravelAllowance(p.getTravelAllowance() != null ? p.getTravelAllowance() : BigDecimal.ZERO);
            inv.setCustomMessage(customMessage);
            inv.setExpiresAt(expiresAt);
            inv.setScheduledFor(scheduledFor);
            inv.setStatus(scheduledFor != null && scheduledFor.isAfter(LocalDateTime.now()) ? "SCHEDULED" : "SENT");
            invitationRepo.save(inv);
            created++;

            byGender.merge(firstNonBlank(t.getGender(), "Unspecified"), 1, Integer::sum);
            byCategory.merge(firstNonBlank(t.getCategory(), "Other"), 1, Integer::sum);
            byCity.merge(firstNonBlank(t.getCity(), "Other"), 1, Integer::sum);
        }

        if (created > 0 && (p.getStatus() == OnsiteProjectStatus.DRAFT || p.getStatus() == OnsiteProjectStatus.OPEN_FOR_INVITES)) {
            p.setStatus(OnsiteProjectStatus.INVITES_SENT);
            projectRepo.save(p);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("sent", created);
        summary.put("skippedDuplicates", skipped);
        summary.put("byGender", byGender);
        summary.put("byCategory", byCategory);
        summary.put("byCity", byCity);
        return summary;
    }

    @Transactional
    public Map<String, Object> updateInvitationStatusByBrand(BrandProfile brand, Long invitationId, String action) {
        OnsiteInvitation inv = invitationRepo.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        if (!Objects.equals(inv.getBrandId(), brand.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        }
        String act = norm(action).toUpperCase();
        if ("WITHDRAW".equals(act)) inv.setStatus("WITHDRAWN");
        else if ("RESEND".equals(act)) { inv.setStatus("SENT"); inv.setScheduledFor(null); }
        else if ("SHORTLIST".equals(act)) inv.setShortlisted(!inv.isShortlisted());
        if ("APPROVE_SHOOT".equals(act)) {
            inv.setAttendanceStatus("COMPLETED");
            inv.setWorkflowStatus("APPROVED_FOR_PAYMENT");
            inv.setShootCompletedAt(inv.getShootCompletedAt() != null ? inv.getShootCompletedAt() : LocalDateTime.now());
        } else if (Set.of("CONFIRMED", "CHECKED_IN", "LATE", "NO_SHOW", "COMPLETED").contains(act)) {
            inv.setAttendanceStatus(act);
            if ("CHECKED_IN".equals(act)) inv.setCheckedInAt(LocalDateTime.now());
            if ("COMPLETED".equals(act)) inv.setShootCompletedAt(LocalDateTime.now());
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
        }
        return toInvitationDto(invitationRepo.save(inv), true);
    }

    public List<Map<String, Object>> listBrandInvitations(Long brandId, Long projectId) {
        List<OnsiteInvitation> list = projectId != null
                ? invitationRepo.findByProjectIdOrderByCreatedAtDescIdDesc(projectId)
                : invitationRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId);
        return list.stream().filter(i -> Objects.equals(i.getBrandId(), brandId))
                .map(i -> toInvitationDto(i, true)).toList();
    }

    // ==================== INFLUENCER SIDE ====================

    public List<Map<String, Object>> listInfluencerInvitations(UserAccount user) {
        String email = norm(user.getEmail());
        List<OnsiteInvitation> byEmail = email.isEmpty() ? List.of() : invitationRepo.findByTalentEmailIgnoreCaseOrderByUpdatedAtDescIdDesc(email);
        List<OnsiteInvitation> out = new ArrayList<>(byEmail);
        talentRepo.findByAccountEmailIgnoreCase(email).ifPresent(tp -> {
            Set<Long> seen = new HashSet<>();
            for (OnsiteInvitation i : out) seen.add(i.getId());
            for (OnsiteInvitation i : invitationRepo.findByTalentIdOrderByUpdatedAtDescIdDesc(tp.getId())) {
                if (seen.add(i.getId())) out.add(i);
            }
        });
        return out.stream().map(i -> toInvitationDto(i, "ACCEPTED".equals(i.getStatus()))).toList();
    }

    @Transactional
    public Map<String, Object> respondInvitation(UserAccount user, Long invitationId, String action, Map<String, Object> body) {
        OnsiteInvitation inv = requireInfluencerInvitation(user, invitationId);
        OnsiteProject p = projectRepo.findById(inv.getProjectId()).orElseThrow();
        String act = norm(action).toUpperCase();

        if ("VIEW".equals(act) && "SENT".equals(inv.getStatus())) {
            inv.setStatus("VIEWED");
            inv.setViewedAt(LocalDateTime.now());
            return toInvitationDto(invitationRepo.save(inv), false);
        }
        if ("DECLINE".equals(act)) {
            inv.setStatus("DECLINED");
            inv.setDeclineReason(str(body, "reason"));
            inv.setRespondedAt(LocalDateTime.now());
            return toInvitationDto(invitationRepo.save(inv), false);
        }
        if ("ACCEPT".equals(act)) {
            if (!bool(body.get("travelConfirmed"))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Please confirm that you will travel to " + firstNonBlank(p.getShootCity(), "the shoot location")
                                + (p.getShootDate() != null ? " on " + p.getShootDate() : "") + ".");
            }
            inv.setStatus("ACCEPTED");
            inv.setWorkflowStatus("ACCEPTED");
            inv.setTravelConfirmed(true);
            inv.setAttendanceStatus("CONFIRMED");
            inv.setRespondedAt(LocalDateTime.now());
            inv = invitationRepo.save(inv);

            // Track hired count on matching mixed-gender slot
            incrementGenderSlotHiredCount(p, inv.getTalentGender());

            if (p.getStatus().getStageIndex() < OnsiteProjectStatus.ACCEPTED.getStageIndex()) {
                p.setStatus(OnsiteProjectStatus.ACCEPTED);
                projectRepo.save(p);
            }

            createAgreementForInvitation(p, inv);
            createMilestonesForInvitation(p, inv);
            addMessage(p.getId(), inv.getTalentId(), "SYSTEM", "System",
                    inv.getTalentName() + " accepted the invitation and confirmed travel to " + p.getShootCity() + ".", false);
            return toInvitationDto(inv, true);
        }
        if ("CHECK_IN".equals(act)) {
            inv.setAttendanceStatus("CHECKED_IN");
            inv.setWorkflowStatus("SHOOT_CHECKED_IN");
            inv.setCheckedInAt(LocalDateTime.now());
            p.setStatus(OnsiteProjectStatus.CHECKED_IN);
            projectRepo.save(p);
            return toInvitationDto(invitationRepo.save(inv), true);
        }
        if ("COMPLETE_SHOOT".equals(act)) {
            inv.setAttendanceStatus("COMPLETED");
            inv.setWorkflowStatus("SHOOT_COMPLETED");
            inv.setShootCompletedAt(LocalDateTime.now());
            p.setStatus(OnsiteProjectStatus.SHOOT_COMPLETED);
            projectRepo.save(p);
            return toInvitationDto(invitationRepo.save(inv), true);
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unsupported action: " + action);
    }

    // ==================== AGREEMENTS ====================

    private void createAgreementForInvitation(OnsiteProject p, OnsiteInvitation inv) {
        if (agreementRepo.findByInvitationId(inv.getId()).isPresent()) return;
        OnsiteAgreement a = new OnsiteAgreement();
        a.setProjectId(p.getId());
        a.setInvitationId(inv.getId());
        a.setBrandId(p.getBrandId());
        a.setTalentId(inv.getTalentId());
        a.setTalentEmail(inv.getTalentEmail());
        a.setTotalBudget(inv.getOfferedBudget().add(inv.getTravelAllowance() != null ? inv.getTravelAllowance() : BigDecimal.ZERO));
        a.setScopeText("On-site ad shoot for \"" + p.getProjectName() + "\" (" + firstNonBlank(p.getBrandProduct(), p.getBrandName()) + ").");
        a.setDeliverablesText("Deliverables: " + String.join(", ", parseJsonList(p.getDeliverablesJson()))
                + "\nPlatforms: " + String.join(", ", parseJsonList(p.getPlatformsJson())));
        a.setScheduleAndTravelText("City: " + firstNonBlank(p.getShootCity(), "TBD")
                + "\nVenue: " + firstNonBlank(p.getVenueAddress(), "Shared upon confirmation")
                + "\nShoot Date: " + (p.getShootDate() != null ? p.getShootDate() : "TBD")
                + "\nTime Slot: " + firstNonBlank(p.getTimeSlot(), "TBD")
                + "\nReporting Time: " + firstNonBlank(p.getReportingTime(), "TBD")
                + "\nTravel & Stay Covered: " + (p.isTravelStayCovered() ? "Yes" : "No")
                + " | Travel Allowance: " + money(inv.getTravelAllowance())
                + "\nWardrobe / Makeup Provided: " + (p.isWardrobeMakeupProvided() ? "Yes" : "No"));
        a.setUsageRightsText("Brand receives commercial digital & social usage rights for approved shoot content for 12 months upon full payment.");
        a.setCancellationTermsText("Cancellation 72+ hours prior incurs no fee. No-show on shoot day forfeits milestone payout and may incur penalty terms.");
        agreementRepo.save(a);
    }

    private void createMilestonesForInvitation(OnsiteProject p, OnsiteInvitation inv) {
        if (!paymentRepo.findByInvitationIdOrderByIdAsc(inv.getId()).isEmpty()) return;
        BigDecimal total = inv.getOfferedBudget() != null ? inv.getOfferedBudget() : BigDecimal.ZERO;
        BigDecimal adv = total.multiply(BigDecimal.valueOf(30)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal shoot = total.multiply(BigDecimal.valueOf(30)).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        BigDecimal appr = total.subtract(adv).subtract(shoot);

        List<OnsitePayment> rows = new ArrayList<>();
        rows.add(buildPayment(p, inv, "ADVANCE", adv));
        rows.add(buildPayment(p, inv, "ON_SHOOT", shoot));
        rows.add(buildPayment(p, inv, "ON_APPROVAL", appr));
        if (inv.getTravelAllowance() != null && inv.getTravelAllowance().compareTo(BigDecimal.ZERO) > 0) {
            rows.add(buildPayment(p, inv, "TRAVEL_ALLOWANCE", inv.getTravelAllowance()));
        }
        paymentRepo.saveAll(rows);
    }

    private OnsitePayment buildPayment(OnsiteProject p, OnsiteInvitation inv, String type, BigDecimal amt) {
        OnsitePayment pay = new OnsitePayment();
        pay.setProjectId(p.getId());
        pay.setInvitationId(inv.getId());
        pay.setBrandId(p.getBrandId());
        pay.setTalentId(inv.getTalentId());
        pay.setTalentName(inv.getTalentName());
        pay.setTalentEmail(inv.getTalentEmail());
        pay.setMilestoneType(type);
        pay.setAmount(amt);
        pay.setStatus("PENDING");
        return pay;
    }

    public List<Map<String, Object>> listBrandAgreements(Long brandId) {
        return agreementRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brandId).stream().map(this::toAgreementDto).toList();
    }

    public List<Map<String, Object>> listInfluencerAgreements(UserAccount user) {
        return agreementRepo.findByTalentEmailIgnoreCaseOrderByCreatedAtDescIdDesc(norm(user.getEmail())).stream().map(this::toAgreementDto).toList();
    }

    @Transactional
    public Map<String, Object> acceptAgreement(Long agreementId, String role, Long actorId, String actorEmail, String sigName, String sigData) {
        OnsiteAgreement a = agreementRepo.findById(agreementId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Agreement not found."));
        if ("BRAND".equals(role) && !Objects.equals(a.getBrandId(), actorId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        if ("INFLUENCER".equals(role) && !norm(a.getTalentEmail()).equalsIgnoreCase(norm(actorEmail))) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");

        String cleanData = (sigData != null && sigData.startsWith("data:image/")) ? sigData : null;
        LocalDateTime now = LocalDateTime.now();
        if ("BRAND".equals(role)) {
            a.setBrandAccepted(true);
            a.setBrandAcceptedAt(now);
            a.setBrandSignatureName(firstNonBlank(sigName, "Brand Representative"));
            if (cleanData != null) a.setBrandSignatureData(cleanData);
        } else {
            a.setTalentAccepted(true);
            a.setTalentAcceptedAt(now);
            a.setTalentSignatureName(firstNonBlank(sigName, "Influencer"));
            if (cleanData != null) a.setTalentSignatureData(cleanData);
        }
        if (a.isBrandAccepted() && a.isTalentAccepted()) {
            a.setStatus("SIGNED");
            projectRepo.findById(a.getProjectId()).ifPresent(p -> {
                if (p.getStatus().getStageIndex() < OnsiteProjectStatus.AGREEMENT_SIGNED.getStageIndex()) {
                    p.setStatus(OnsiteProjectStatus.AGREEMENT_SIGNED);
                    projectRepo.save(p);
                }
            });
        } else {
            a.setStatus("PARTIALLY_ACCEPTED");
        }
        return toAgreementDto(agreementRepo.save(a));
    }

    // ==================== SUBMISSIONS ====================

    @Transactional
    public Map<String, Object> submitContent(UserAccount user, Long invitationId, String title, String fileUrl, String notes) {
        return submitContent(user, invitationId, title, fileUrl, notes, "DRAFT_SUBMITTED");
    }

    @Transactional
    public Map<String, Object> submitContent(UserAccount user, Long invitationId, String title, String fileUrl, String notes, String stage) {
        OnsiteInvitation inv = requireInfluencerInvitation(user, invitationId);
        OnsiteProject p = projectRepo.findById(inv.getProjectId()).orElseThrow();
        List<OnsiteSubmission> prev = submissionRepo.findByInvitationIdOrderByVersionDescIdDesc(invitationId);
        int nextVer = prev.isEmpty() ? 1 : prev.get(0).getVersion() + 1;

        String st = "FINAL_DRAFT_SUBMITTED".equalsIgnoreCase(stage) ? "FINAL_DRAFT_SUBMITTED" : "DRAFT_SUBMITTED";
        inv.setWorkflowStatus(st);
        invitationRepo.save(inv);

        OnsiteSubmission s = new OnsiteSubmission();
        s.setProjectId(p.getId());
        s.setInvitationId(inv.getId());
        s.setBrandId(p.getBrandId());
        s.setTalentId(inv.getTalentId());
        s.setTalentName(inv.getTalentName());
        s.setTalentEmail(inv.getTalentEmail());
        s.setDeliverableTitle(firstNonBlank(title, "FINAL_DRAFT_SUBMITTED".equals(st) ? "Final Draft / Live Link" : "Initial Draft"));
        s.setFileUrl(requireNonBlank(fileUrl, "File or link is required."));
        s.setNotes(norm(notes));
        s.setVersion(nextVer);
        s.setStatus(st);
        s = submissionRepo.save(s);

        p.setStatus(OnsiteProjectStatus.CONTENT_SUBMITTED);
        projectRepo.save(p);
        return toSubmissionDto(s);
    }

    @Transactional
    public Map<String, Object> reviewSubmission(BrandProfile brand, Long submissionId, String action, String feedback, boolean usageRightsConfirmed) {
        OnsiteSubmission s = submissionRepo.findById(submissionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Submission not found."));
        if (!Objects.equals(s.getBrandId(), brand.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");

        String act = norm(action).toUpperCase();
        s.setBrandFeedback(norm(feedback));
        s.setReviewedAt(LocalDateTime.now());
        if ("APPROVE_DRAFT".equals(act)) {
            s.setStatus("DRAFT_APPROVED");
            submissionRepo.save(s);
            invitationRepo.findById(s.getInvitationId()).ifPresent(inv -> {
                inv.setWorkflowStatus("DRAFT_APPROVED");
                invitationRepo.save(inv);
            });
        } else if ("APPROVE".equals(act) || "APPROVE_FINAL".equals(act)) {
            s.setStatus("APPROVED_FOR_PAYMENT");
            s.setUsageRightsConfirmed(usageRightsConfirmed);
            submissionRepo.save(s);
            invitationRepo.findById(s.getInvitationId()).ifPresent(inv -> {
                inv.setWorkflowStatus("APPROVED_FOR_PAYMENT");
                invitationRepo.save(inv);
            });

            projectRepo.findById(s.getProjectId()).ifPresent(p -> {
                p.setStatus(OnsiteProjectStatus.APPROVED);
                projectRepo.save(p);
            });
        } else {
            s.setStatus("CHANGES_REQUESTED");
            s.setRevisionCount((s.getRevisionCount() == null ? 0 : s.getRevisionCount()) + 1);
            submissionRepo.save(s);
            invitationRepo.findById(s.getInvitationId()).ifPresent(inv -> {
                inv.setWorkflowStatus("CHANGES_REQUESTED");
                invitationRepo.save(inv);
            });
        }
        return toSubmissionDto(s);
    }

    public List<Map<String, Object>> listBrandSubmissions(Long brandId) {
        return submissionRepo.findByBrandIdOrderBySubmittedAtDescIdDesc(brandId).stream().map(this::toSubmissionDto).toList();
    }

    public List<Map<String, Object>> listInfluencerSubmissions(UserAccount user) {
        return submissionRepo.findByTalentEmailIgnoreCaseOrderBySubmittedAtDescIdDesc(norm(user.getEmail())).stream().map(this::toSubmissionDto).toList();
    }

    // ==================== PAYMENTS ====================

    @Transactional
    public Map<String, Object> markPaymentPaid(BrandProfile brand, Long paymentId, String paymentRef) {
        OnsitePayment pay = paymentRepo.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found."));
        if (!Objects.equals(pay.getBrandId(), brand.getId())) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        pay.setStatus("PAID");
        pay.setPaidAt(LocalDateTime.now());
        pay.setPaymentRef(firstNonBlank(paymentRef, "ONS-PAY-" + pay.getId() + "-" + System.currentTimeMillis() % 10000));
        paymentRepo.save(pay);
        recordInvoice(brand.getId(), pay.getPaymentRef(), pay.getAmount());
        return toPaymentDto(pay);
    }

    public List<Map<String, Object>> listBrandPayments(Long brandId) {
        return paymentRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brandId).stream().map(this::toPaymentDto).toList();
    }

    public List<Map<String, Object>> listInfluencerPayments(UserAccount user) {
        return paymentRepo.findByTalentEmailIgnoreCaseOrderByCreatedAtDescIdDesc(norm(user.getEmail())).stream().map(this::toPaymentDto).toList();
    }

    // ==================== MESSAGES & REVIEWS ====================

    public List<Map<String, Object>> listMessages(Long projectId) {
        return messageRepo.findByProjectIdOrderByCreatedAtAscIdAsc(projectId).stream().map(this::toMessageDto).toList();
    }

    @Transactional
    public Map<String, Object> addMessage(Long projectId, Long recipientTalentId, String role, String senderName, String body, boolean announcement) {
        OnsiteMessage m = new OnsiteMessage();
        m.setProjectId(projectId);
        m.setRecipientTalentId(recipientTalentId);
        m.setSenderRole(role);
        m.setSenderName(senderName);
        m.setBody(requireNonBlank(body, "Message cannot be empty."));
        m.setAnnouncement(announcement);
        return toMessageDto(messageRepo.save(m));
    }

    @Transactional
    public Map<String, Object> addReview(Long projectId, Long invitationId, String reviewerRole, Long reviewerId, String revieweeRole, Long revieweeId, Integer rating, String comment) {
        int r = rating == null ? 5 : Math.max(1, Math.min(5, rating));
        OnsiteReview rev = new OnsiteReview();
        rev.setProjectId(projectId);
        rev.setInvitationId(invitationId);
        rev.setReviewerRole(reviewerRole);
        rev.setReviewerId(reviewerId);
        rev.setRevieweeRole(revieweeRole);
        rev.setRevieweeId(revieweeId);
        rev.setRating(r);
        rev.setComment(norm(comment));
        rev = reviewRepo.save(rev);
        return Map.of("id", rev.getId(), "rating", rev.getRating(), "comment", rev.getComment());
    }

    // ==================== ANALYTICS ====================

    public Map<String, Object> getBrandAnalytics(Long brandId) {
        List<OnsiteProject> projects = projectRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId);
        List<OnsiteInvitation> invites = invitationRepo.findByBrandIdOrderByUpdatedAtDescIdDesc(brandId);
        List<OnsitePayment> payments = paymentRepo.findByBrandIdOrderByCreatedAtDescIdDesc(brandId);

        long sent = invites.stream().filter(i -> !"WITHDRAWN".equals(i.getStatus())).count();
        long accepted = invites.stream().filter(i -> "ACCEPTED".equals(i.getStatus())).count();
        long declined = invites.stream().filter(i -> "DECLINED".equals(i.getStatus())).count();
        long pending = invites.stream().filter(i -> Set.of("SENT", "VIEWED", "SCHEDULED", "NO_REPLY").contains(i.getStatus())).count();
        long totalReach = invites.stream().filter(i -> "ACCEPTED".equals(i.getStatus())).mapToLong(i -> i.getTalentFollowers() != null ? i.getTalentFollowers() : 0L).sum();
        BigDecimal totalSpend = payments.stream().filter(p -> "PAID".equals(p.getStatus())).map(OnsitePayment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Integer> byGender = new LinkedHashMap<>();
        Map<String, Integer> byCategory = new LinkedHashMap<>();
        Map<String, Integer> byCity = new LinkedHashMap<>();
        for (OnsiteInvitation i : invites) {
            if ("ACCEPTED".equals(i.getStatus())) {
                byGender.merge(firstNonBlank(i.getTalentGender(), "Unspecified"), 1, Integer::sum);
                byCategory.merge(firstNonBlank(i.getTalentCategory(), "Other"), 1, Integer::sum);
                byCity.merge(firstNonBlank(i.getTalentCity(), "Other"), 1, Integer::sum);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("totalProjects", projects.size());
        out.put("invitesSent", sent);
        out.put("accepted", accepted);
        out.put("declined", declined);
        out.put("pending", pending);
        out.put("acceptanceRate", sent > 0 ? Math.round((accepted * 100.0) / sent) : 0);
        out.put("totalReachEstimate", totalReach);
        out.put("totalSpendPaid", totalSpend);
        out.put("costPerInfluencer", accepted > 0 ? totalSpend.divide(BigDecimal.valueOf(accepted), 2, RoundingMode.HALF_UP) : BigDecimal.ZERO);
        out.put("byGender", byGender);
        out.put("byCategory", byCategory);
        out.put("byCity", byCity);
        return out;
    }

    // ==================== HELPERS & MAPPERS ====================

    private void recordInvoice(Long brandId, String ref, BigDecimal amount) {
        if (brandId == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) return;
        PaymentInvoice inv = new PaymentInvoice();
        inv.setBrandId(brandId);
        inv.setInvoiceNumber(ref);
        inv.setSubtotal(amount);
        inv.setGstAmount(BigDecimal.ZERO);
        inv.setTdsAmount(BigDecimal.ZERO);
        inv.setTotalAmount(amount);
        inv.setStatus("PAID");
        inv.setCreatedAt(LocalDateTime.now());
        invoiceRepo.save(inv);
    }

    private void applyProjectFields(OnsiteProject p, Map<String, Object> b) {
        if (b.containsKey("brandProduct")) p.setBrandProduct(str(b, "brandProduct"));
        if (b.containsKey("objective")) p.setObjective(str(b, "objective"));
        if (b.containsKey("brief")) p.setBrief(str(b, "brief"));
        if (b.containsKey("projectType")) p.setProjectType(normalizeProjectType(str(b, "projectType")));
        if (b.containsKey("collaborationCategory")) p.setCollaborationCategory(normalizeCollabCategory(str(b, "collaborationCategory")));
        if (b.containsKey("shippingRequired")) p.setShippingRequired(bool(b.get("shippingRequired")));
        if (b.containsKey("draftDeadline")) p.setDraftDeadline(parseDate(b.get("draftDeadline")));
        if (b.containsKey("finalPostDate")) p.setFinalPostDate(parseDate(b.get("finalPostDate")));
        if (b.containsKey("genderSlots")) {
            try { p.setGenderSlotsJson(MAPPER.writeValueAsString(b.get("genderSlots"))); } catch (Exception ignored) {}
        }
        if (b.containsKey("shootCity")) p.setShootCity(str(b, "shootCity"));
        if (b.containsKey("venueAddress")) p.setVenueAddress(str(b, "venueAddress"));
        if (b.containsKey("shootDate")) p.setShootDate(parseDate(b.get("shootDate")));
        if (b.containsKey("shootEndDate")) p.setShootEndDate(parseDate(b.get("shootEndDate")));
        if (b.containsKey("timeSlot")) p.setTimeSlot(str(b, "timeSlot"));
        if (b.containsKey("shootDuration")) p.setShootDuration(str(b, "shootDuration"));
        if (b.containsKey("shootDays")) { Integer d = parseInt(b.get("shootDays")); if (d != null && d > 0) p.setShootDays(d); }
        if (b.containsKey("platforms")) p.setPlatformsJson(toJsonList(b.get("platforms")));
        if (b.containsKey("deliverables")) p.setDeliverablesJson(toJsonList(b.get("deliverables")));
        if (b.containsKey("budgetPerInfluencer")) p.setBudgetPerInfluencer(nvl(parseDecimal(b.get("budgetPerInfluencer"))));
        if (b.containsKey("totalBudget")) p.setTotalBudget(nvl(parseDecimal(b.get("totalBudget"))));
        if (b.containsKey("travelStayCovered")) p.setTravelStayCovered(bool(b.get("travelStayCovered")));
        if (b.containsKey("travelAllowance")) p.setTravelAllowance(nvl(parseDecimal(b.get("travelAllowance"))));
        if (b.containsKey("wardrobeMakeupProvided")) p.setWardrobeMakeupProvided(bool(b.get("wardrobeMakeupProvided")));
        if (b.containsKey("reportingTime")) p.setReportingTime(str(b, "reportingTime"));
        if (b.containsKey("contactPerson")) p.setContactPerson(str(b, "contactPerson"));
        if (b.containsKey("contactPhone")) p.setContactPhone(str(b, "contactPhone"));
        if (b.containsKey("inviteDeadline")) p.setInviteDeadline(parseDate(b.get("inviteDeadline")));
        if (b.containsKey("categories")) p.setCategoriesJson(toJsonList(b.get("categories")));
        if (b.containsKey("genderRequirement")) p.setGenderRequirementJson(toJsonList(b.get("genderRequirement")));
        if (b.containsKey("followerMin")) p.setFollowerMin(parseLong(b.get("followerMin")));
        if (b.containsKey("followerMax")) p.setFollowerMax(parseLong(b.get("followerMax")));
        if (b.containsKey("languages")) p.setLanguagesJson(toJsonList(b.get("languages")));
        if (b.containsKey("notes")) p.setNotes(str(b, "notes"));
        if (b.containsKey("referenceLinks")) p.setReferenceLinksJson(toJsonList(b.get("referenceLinks")));
        if (b.containsKey("coverImageUrl")) p.setCoverImageUrl(str(b, "coverImageUrl"));
        if (b.containsKey("brandLogoUrl")) p.setBrandLogoUrl(str(b, "brandLogoUrl"));
    }

    private OnsiteProject requireBrandProject(Long brandId, Long projectId) {
        OnsiteProject p = projectRepo.findById(projectId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "On-site project not found."));
        if (!Objects.equals(p.getBrandId(), brandId)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized.");
        return p;
    }

    private OnsiteInvitation requireInfluencerInvitation(UserAccount user, Long invitationId) {
        OnsiteInvitation inv = invitationRepo.findById(invitationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invitation not found."));
        if (!norm(inv.getTalentEmail()).equalsIgnoreCase(norm(user.getEmail()))) {
            Optional<TalentProfile> tp = talentRepo.findByAccountEmailIgnoreCase(norm(user.getEmail()));
            if (tp.isEmpty() || !Objects.equals(tp.get().getId(), inv.getTalentId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not authorized for this invitation.");
            }
        }
        return inv;
    }

    private Map<String, Object> toProjectDto(OnsiteProject p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("brandId", p.getBrandId());
        m.put("brandName", p.getBrandName());
        m.put("projectName", p.getProjectName());
        m.put("brandProduct", p.getBrandProduct());
        m.put("objective", p.getObjective());
        m.put("brief", p.getBrief());
        m.put("projectType", p.getProjectType());
        m.put("collaborationCategory", p.getCollaborationCategory());
        m.put("shippingRequired", p.isShippingRequired());
        m.put("draftDeadline", p.getDraftDeadline());
        m.put("finalPostDate", p.getFinalPostDate());
        m.put("genderSlots", parseGenderSlots(p.getGenderSlotsJson()));
        m.put("shootCity", p.getShootCity());
        m.put("venueAddress", p.getVenueAddress());
        m.put("shootDate", p.getShootDate());
        m.put("shootEndDate", p.getShootEndDate());
        m.put("timeSlot", p.getTimeSlot());
        m.put("shootDuration", p.getShootDuration());
        m.put("shootDays", p.getShootDays());
        m.put("platforms", parseJsonList(p.getPlatformsJson()));
        m.put("deliverables", parseJsonList(p.getDeliverablesJson()));
        m.put("budgetPerInfluencer", p.getBudgetPerInfluencer());
        m.put("totalBudget", p.getTotalBudget());
        m.put("travelStayCovered", p.isTravelStayCovered());
        m.put("travelAllowance", p.getTravelAllowance());
        m.put("wardrobeMakeupProvided", p.isWardrobeMakeupProvided());
        m.put("reportingTime", p.getReportingTime());
        m.put("contactPerson", p.getContactPerson());
        m.put("contactPhone", p.getContactPhone());
        m.put("inviteDeadline", p.getInviteDeadline());
        m.put("categories", parseJsonList(p.getCategoriesJson()));
        m.put("genderRequirement", parseJsonList(p.getGenderRequirementJson()));
        m.put("followerMin", p.getFollowerMin());
        m.put("followerMax", p.getFollowerMax());
        m.put("languages", parseJsonList(p.getLanguagesJson()));
        m.put("notes", p.getNotes());
        m.put("referenceLinks", parseJsonList(p.getReferenceLinksJson()));
        m.put("coverImageUrl", p.getCoverImageUrl());
        m.put("brandLogoUrl", p.getBrandLogoUrl());
        m.put("status", p.getStatus().name());
        m.put("statusLabel", p.getStatus().getLabel());
        m.put("archived", p.isArchived());
        m.put("inviteCount", invitationRepo.findByProjectIdOrderByCreatedAtDescIdDesc(p.getId()).size());
        return m;
    }

    private Map<String, Object> toInvitationDto(OnsiteInvitation i, boolean revealVenue) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", i.getId());
        m.put("projectId", i.getProjectId());
        m.put("brandId", i.getBrandId());
        m.put("talentId", i.getTalentId());
        m.put("talentName", i.getTalentName());
        m.put("talentCategory", i.getTalentCategory());
        m.put("talentGender", i.getTalentGender());
        m.put("talentCity", i.getTalentCity());
        m.put("talentFollowers", i.getTalentFollowers());
        m.put("offeredBudget", i.getOfferedBudget());
        m.put("travelAllowance", i.getTravelAllowance());
        m.put("customMessage", i.getCustomMessage());
        m.put("status", i.getStatus());
        m.put("workflowStatus", i.getWorkflowStatus());
        m.put("travelConfirmed", i.isTravelConfirmed());
        m.put("declineReason", i.getDeclineReason());
        m.put("expiresAt", i.getExpiresAt());
        m.put("attendanceStatus", i.getAttendanceStatus());
        m.put("checkedInAt", i.getCheckedInAt() != null ? i.getCheckedInAt().format(DT_FMT) : null);
        m.put("shortlisted", i.isShortlisted());
        projectRepo.findById(i.getProjectId()).ifPresent(p -> {
            m.put("projectName", p.getProjectName());
            m.put("brandName", p.getBrandName());
            m.put("brandProduct", p.getBrandProduct());
            m.put("brief", p.getBrief());
            m.put("projectType", p.getProjectType());
            m.put("collaborationCategory", p.getCollaborationCategory());
            m.put("city", p.getShootCity());
            m.put("shootCity", p.getShootCity());
            m.put("shootDate", p.getShootDate());
            m.put("shootOrDeadlineDate", p.getFinalPostDate() != null ? p.getFinalPostDate() : p.getShootDate());
            m.put("draftDeadline", p.getDraftDeadline());
            m.put("finalPostDate", p.getFinalPostDate());
            m.put("shippingRequired", p.isShippingRequired());
            m.put("budgetPerCreator", i.getOfferedBudget());
            m.put("deliverables", parseJsonList(p.getDeliverablesJson()));
            m.put("travelStayCovered", p.isTravelStayCovered());
            m.put("wardrobeMakeupProvided", p.isWardrobeMakeupProvided());
            // Server-side field masking: BEFORE ACCEPT => explicitly null; AFTER ACCEPT => full unmasked details
            m.put("venueAddress", revealVenue ? p.getVenueAddress() : null);
            m.put("reportingTime", revealVenue ? p.getReportingTime() : null);
            m.put("timeSlot", revealVenue ? p.getTimeSlot() : null);
            m.put("shootDuration", revealVenue ? p.getShootDuration() : null);
            m.put("contactPerson", revealVenue ? p.getContactPerson() : null);
            m.put("brandContactPerson", revealVenue ? p.getContactPerson() : null);
            m.put("contactPhone", revealVenue ? p.getContactPhone() : null);
            m.put("brandContactPhone", revealVenue ? p.getContactPhone() : null);
            m.put("referenceLinks", revealVenue ? parseJsonList(p.getReferenceLinksJson()) : null);
        });
        return m;
    }

    private Map<String, Object> toAgreementDto(OnsiteAgreement a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("projectId", a.getProjectId());
        m.put("invitationId", a.getInvitationId());
        m.put("status", a.getStatus());
        m.put("totalBudget", a.getTotalBudget());
        m.put("scopeText", a.getScopeText());
        m.put("deliverablesText", a.getDeliverablesText());
        m.put("scheduleAndTravelText", a.getScheduleAndTravelText());
        m.put("usageRightsText", a.getUsageRightsText());
        m.put("cancellationTermsText", a.getCancellationTermsText());
        m.put("brandAccepted", a.isBrandAccepted());
        m.put("brandAcceptedAt", a.getBrandAcceptedAt() != null ? a.getBrandAcceptedAt().format(DT_FMT) : null);
        m.put("brandSignatureName", a.getBrandSignatureName());
        m.put("brandSignatureData", a.getBrandSignatureData());
        m.put("talentAccepted", a.isTalentAccepted());
        m.put("talentAcceptedAt", a.getTalentAcceptedAt() != null ? a.getTalentAcceptedAt().format(DT_FMT) : null);
        m.put("talentSignatureName", a.getTalentSignatureName());
        m.put("talentSignatureData", a.getTalentSignatureData());
        projectRepo.findById(a.getProjectId()).ifPresent(p -> m.put("projectName", p.getProjectName()));
        return m;
    }

    private Map<String, Object> toSubmissionDto(OnsiteSubmission s) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", s.getId());
        m.put("projectId", s.getProjectId());
        m.put("invitationId", s.getInvitationId());
        m.put("talentName", s.getTalentName());
        m.put("deliverableTitle", s.getDeliverableTitle());
        m.put("fileUrl", s.getFileUrl());
        m.put("notes", s.getNotes());
        m.put("version", s.getVersion());
        m.put("revisionCount", s.getRevisionCount());
        m.put("status", s.getStatus());
        m.put("brandFeedback", s.getBrandFeedback());
        m.put("usageRightsConfirmed", s.isUsageRightsConfirmed());
        m.put("submittedAt", s.getSubmittedAt() != null ? s.getSubmittedAt().format(DT_FMT) : null);
        projectRepo.findById(s.getProjectId()).ifPresent(p -> m.put("projectName", p.getProjectName()));
        return m;
    }

    private Map<String, Object> toPaymentDto(OnsitePayment p) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("projectId", p.getProjectId());
        m.put("invitationId", p.getInvitationId());
        m.put("talentName", p.getTalentName());
        m.put("milestoneType", p.getMilestoneType());
        m.put("amount", p.getAmount());
        m.put("status", p.getStatus());
        m.put("paymentRef", p.getPaymentRef());
        m.put("paidAt", p.getPaidAt() != null ? p.getPaidAt().format(DT_FMT) : null);
        projectRepo.findById(p.getProjectId()).ifPresent(pr -> m.put("projectName", pr.getProjectName()));
        return m;
    }

    private Map<String, Object> toMessageDto(OnsiteMessage msg) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", msg.getId());
        m.put("projectId", msg.getProjectId());
        m.put("recipientTalentId", msg.getRecipientTalentId());
        m.put("senderRole", msg.getSenderRole());
        m.put("senderName", msg.getSenderName());
        m.put("body", msg.getBody());
        m.put("announcement", msg.isAnnouncement());
        m.put("createdAt", msg.getCreatedAt() != null ? msg.getCreatedAt().format(DT_FMT) : null);
        return m;
    }

    private String toJsonList(Object raw) {
        List<String> list = new ArrayList<>();
        if (raw instanceof Collection<?> col) {
            for (Object o : col) if (o != null && !o.toString().isBlank()) list.add(o.toString().trim());
        } else if (raw instanceof String s && !s.isBlank()) {
            for (String part : s.split("[,\\n]+")) if (!part.isBlank()) list.add(part.trim());
        }
        try { return MAPPER.writeValueAsString(list); } catch (Exception e) { return "[]"; }
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try { return MAPPER.readValue(json, LIST_STRING); } catch (Exception e) { return List.of(); }
    }

    private Set<String> csvLowerSet(String csv) {
        Set<String> set = new HashSet<>();
        if (csv != null && !csv.isBlank()) {
            for (String s : csv.split(",")) if (!s.isBlank()) set.add(s.trim().toLowerCase());
        }
        return set;
    }

    private List<Long> parseLongList(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw instanceof Collection<?> col) {
            for (Object o : col) { Long v = parseLong(o); if (v != null) out.add(v); }
        }
        return out;
    }

    private String normalizeProjectType(String raw) {
        String u = norm(raw).toUpperCase().replace('-', '_').replace(' ', '_');
        if (u.contains("REMOTE")) return "REMOTE";
        if (u.contains("HYBRID")) return "HYBRID";
        return "ON_SITE";
    }

    private String normalizeCollabCategory(String raw) {
        String u = norm(raw).toUpperCase().replaceAll("[^A-Z]+", "_");
        for (String c : List.of("PRODUCT_LAUNCH", "PRODUCT_REVIEW", "EVENT_APPEARANCE", "BRAND_COMMERCIAL", "GIVEAWAY_FESTIVE", "BRAND_AMBASSADORSHIP", "OTHER")) {
            if (u.contains(c) || c.startsWith(u)) return c;
        }
        return "OTHER";
    }

    private List<Map<String, Object>> parseGenderSlots(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return MAPPER.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    private void incrementGenderSlotHiredCount(OnsiteProject p, String talentGender) {
        List<Map<String, Object>> slots = new ArrayList<>(parseGenderSlots(p.getGenderSlotsJson()));
        if (slots.isEmpty()) return;
        String g = norm(talentGender).toUpperCase();
        boolean updated = false;
        for (Map<String, Object> slot : slots) {
            String sg = String.valueOf(slot.getOrDefault("gender", "")).toUpperCase();
            if (sg.equals(g) || "BOTH".equals(sg)) {
                int hired = 0;
                try { hired = Integer.parseInt(String.valueOf(slot.getOrDefault("hiredCount", 0))); } catch (Exception ignored) {}
                slot.put("hiredCount", hired + 1);
                updated = true;
                break;
            }
        }
        if (updated) {
            try {
                p.setGenderSlotsJson(MAPPER.writeValueAsString(slots));
                projectRepo.save(p);
            } catch (Exception ignored) {}
        }
    }

    private String money(BigDecimal a) { return "₹" + nvl(a).setScale(0, RoundingMode.HALF_UP).toPlainString(); }
    private BigDecimal nvl(BigDecimal a) { return a == null ? BigDecimal.ZERO : a; }
    private String str(Map<String, Object> b, String k) { return b == null || b.get(k) == null ? "" : b.get(k).toString().trim(); }
    private String norm(String s) { return s == null ? "" : s.trim(); }
    private String firstNonBlank(String... vs) { for (String v : vs) if (v != null && !v.isBlank()) return v.trim(); return ""; }
    private String requireNonBlank(String v, String err) { if (v == null || v.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, err); return v.trim(); }
    private boolean bool(Object v) { return v instanceof Boolean b ? b : (v != null && "true".equalsIgnoreCase(v.toString().trim())); }
    private BigDecimal parseDecimal(Object v) { try { return v == null || v.toString().isBlank() ? null : new BigDecimal(v.toString().replaceAll("[^0-9.]", "")); } catch (Exception e) { return null; } }
    private Long parseLong(Object v) { try { return v == null || v.toString().isBlank() ? null : Long.parseLong(v.toString().trim()); } catch (Exception e) { return null; } }
    private Integer parseInt(Object v) { try { return v == null || v.toString().isBlank() ? null : Integer.parseInt(v.toString().trim()); } catch (Exception e) { return null; } }
    private LocalDate parseDate(Object v) { try { return v == null || v.toString().isBlank() ? null : LocalDate.parse(v.toString().trim()); } catch (Exception e) { return null; } }
}
