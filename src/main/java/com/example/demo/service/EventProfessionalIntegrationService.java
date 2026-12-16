package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class EventProfessionalIntegrationService {

    private static final String MODULE = "EVENT_MANAGEMENT";
    private static final String PBK_TAG_PREFIX = "[PBK:";
    private static final Set<String> CLOSED_BOOKING_STATUSES = Set.of("CANCELLED", "REJECTED", "COMPLETED");

    private final EventRepository eventRepository;
    private final EventOpportunityRepository opportunityRepository;
    private final EventOpportunityApplicationRepository applicationRepository;
    private final EventProfessionalBookingRepository profBookingRepository;
    private final EventScheduleItemRepository scheduleRepository;
    private final EventExpenseRepository expenseRepository;
    private final UserAccountRepository userAccountRepository;
    private final VendorNotificationRepository notificationRepository;
    private final PlatformContractService contractService;
    private final PlatformPaymentService paymentService;
    private final PlatformContractRepository contractRepository;
    private final PlatformPaymentRecordRepository paymentRecordRepository;
    private final AuditLogService auditLogService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private EventPaymentRecordRepository eventPaymentRecordRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalAvailabilitySyncService availabilitySyncService;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private ProfessionalPlanGuardService planGuardService;

    public EventProfessionalIntegrationService(
            EventRepository eventRepository,
            EventOpportunityRepository opportunityRepository,
            EventOpportunityApplicationRepository applicationRepository,
            EventProfessionalBookingRepository profBookingRepository,
            EventScheduleItemRepository scheduleRepository,
            EventExpenseRepository expenseRepository,
            UserAccountRepository userAccountRepository,
            VendorNotificationRepository notificationRepository,
            PlatformContractService contractService,
            PlatformPaymentService paymentService,
            PlatformContractRepository contractRepository,
            PlatformPaymentRecordRepository paymentRecordRepository,
            AuditLogService auditLogService) {
        this.eventRepository = eventRepository;
        this.opportunityRepository = opportunityRepository;
        this.applicationRepository = applicationRepository;
        this.profBookingRepository = profBookingRepository;
        this.scheduleRepository = scheduleRepository;
        this.expenseRepository = expenseRepository;
        this.userAccountRepository = userAccountRepository;
        this.notificationRepository = notificationRepository;
        this.contractService = contractService;
        this.paymentService = paymentService;
        this.contractRepository = contractRepository;
        this.paymentRecordRepository = paymentRecordRepository;
        this.auditLogService = auditLogService;
    }

    // ==================== ORGANIZER: OPPORTUNITIES & DISCOVERY ====================

    public List<Map<String, Object>> listOrganizerOpportunities(UserAccount org, Long eventId) {
        List<EventOpportunity> list;
        if (eventId != null) {
            Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));
            list = opportunityRepository.findByEventAndOrganizerOrderByIdDesc(ev, org);
        } else {
            list = opportunityRepository.findByOrganizerOrderByIdDesc(org);
        }
        return list.stream().map(o -> toOpportunityMap(o, null)).toList();
    }

    @Transactional
    public Map<String, Object> createOpportunity(UserAccount org, Map<String, Object> body) {
        Long eventId = toLong(body.get("eventId"));
        if (eventId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "eventId is required.");
        }
        Event ev = eventRepository.findByIdAndOrganizer(eventId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event not found."));

        String title = requireNonBlank(str(body.get("title")), "Opportunity title");
        String category = requireNonBlank(str(body.get("requiredCategory")), "Required category");
        BigDecimal budgetMin = nonNegative(toDecimal(body.get("budgetMin"), BigDecimal.ZERO), "budgetMin");
        BigDecimal budgetMax = nonNegative(toDecimal(body.get("budgetMax"), budgetMin), "budgetMax");
        if (budgetMax.compareTo(budgetMin) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "budgetMax cannot be less than budgetMin.");
        }

        LocalDate eventDate = parseDate(body.get("eventDate"));
        if (eventDate == null) eventDate = ev.getEventDate();
        LocalDate deadline = parseDate(body.get("applicationDeadline"));
        if (deadline != null && deadline.isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Application deadline cannot be in the past.");
        }

        String status = strOrDefault(body.get("status"), "PUBLISHED").toUpperCase();
        if (!Set.of("DRAFT", "PUBLISHED").contains(status)) {
            status = "PUBLISHED";
        }

        EventOpportunity opp = new EventOpportunity();
        opp.setOpportunityCode("EOP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        opp.setOrganizer(org);
        opp.setEvent(ev);
        opp.setTitle(title);
        opp.setRequiredCategory(category);
        opp.setRequiredSkills(trimOrNull(str(body.get("requiredSkills"))));
        opp.setCity(strOrDefault(body.get("city"), ev.getCity() != null ? ev.getCity() : "India"));
        opp.setLocationDetails(strOrDefault(body.get("locationDetails"), ev.getAddress()));
        opp.setEventDate(eventDate);
        opp.setStartTime(strOrDefault(body.get("startTime"), ev.getStartTime()));
        opp.setEndTime(strOrDefault(body.get("endTime"), ev.getEndTime()));
        opp.setBudgetMin(budgetMin);
        opp.setBudgetMax(budgetMax);
        opp.setSlotsAvailable(Math.max(1, toInt(body.get("slotsAvailable"), 1)));
        opp.setApplicationDeadline(deadline);
        opp.setDescription(trimOrNull(str(body.get("description"))));
        opp.setStatus(status);
        opp.setCreatedAt(LocalDateTime.now());
        opp.setUpdatedAt(LocalDateTime.now());

        EventOpportunity saved = opportunityRepository.save(opp);
        auditLogService.record(org, "CREATE_EVENT_OPPORTUNITY", MODULE, saved.getId(), null, saved.getStatus(),
                "Published event opportunity " + saved.getOpportunityCode() + " (" + saved.getTitle() + ")");

        if ("PUBLISHED".equals(saved.getStatus())) {
            notifyMatchingProfessionals(saved);
        }
        return toOpportunityMap(saved, null);
    }

    @Transactional
    public Map<String, Object> updateOpportunityStatus(UserAccount org, Long id, String statusRaw) {
        EventOpportunity opp = opportunityRepository.findByIdAndOrganizer(id, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event opportunity not found."));
        String next = strOrDefault(statusRaw, "").toUpperCase();
        if (!Set.of("DRAFT", "PUBLISHED", "CLOSED", "FILLED", "CANCELLED").contains(next)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid opportunity status.");
        }
        String prev = opp.getStatus();
        opp.setStatus(next);
        opp.setUpdatedAt(LocalDateTime.now());
        EventOpportunity saved = opportunityRepository.save(opp);
        auditLogService.record(org, "UPDATE_EVENT_OPPORTUNITY_STATUS", MODULE, saved.getId(), prev, next,
                "Updated event opportunity " + saved.getOpportunityCode() + " to " + next);
        return toOpportunityMap(saved, null);
    }

    public List<Map<String, Object>> discoverProfessionals(
            String category, String city, String q, Integer minExperience, Boolean verifiedOnly) {
        String catNorm = norm(category);
        String cityNorm = norm(city);
        String qNorm = norm(q);
        boolean onlyApproved = verifiedOnly == null || verifiedOnly;

        return userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR)).stream()
                .filter(u -> !u.isSuspended())
                .filter(u -> !onlyApproved || u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(u -> catNorm.isEmpty() || containsIgnoreCase(u.getProfessionalCategory(), catNorm)
                        || containsIgnoreCase(u.getPortfolioOrBio(), catNorm))
                .filter(u -> cityNorm.isEmpty() || containsIgnoreCase(u.getCity(), cityNorm))
                .filter(u -> minExperience == null || containsIgnoreCase(u.getExperienceCategory(), String.valueOf(minExperience)))
                .filter(u -> qNorm.isEmpty()
                        || containsIgnoreCase(u.getFullName(), qNorm)
                        || containsIgnoreCase(u.getProfessionalCategory(), qNorm)
                        || containsIgnoreCase(u.getExperienceCategory(), qNorm)
                        || containsIgnoreCase(u.getPortfolioOrBio(), qNorm)
                        || containsIgnoreCase(u.getCity(), qNorm))
                .map(u -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", u.getId());
                    m.put("fullName", u.getFullName());
                    m.put("professionalCategory", u.getProfessionalCategory() != null ? u.getProfessionalCategory() : "Professional");
                    m.put("experienceCategory", u.getExperienceCategory() != null ? u.getExperienceCategory() : "");
                    m.put("city", u.getCity() != null ? u.getCity() : "India");
                    m.put("portfolioOrBio", u.getPortfolioOrBio() != null ? u.getPortfolioOrBio() : "");
                    m.put("verificationStatus", u.getVerificationStatus() != null ? u.getVerificationStatus().name() : "PENDING");
                    m.put("verified", u.getVerificationStatus() == VerificationStatus.APPROVED);
                    m.put("activeBookingsCount", profBookingRepository.findByProfessionalOrderByIdDesc(u).stream()
                            .filter(b -> !CLOSED_BOOKING_STATUSES.contains(b.getStatus())).count());
                    return m;
                }).toList();
    }

    // ==================== ORGANIZER: APPLICATIONS & BOOKING LIFECYCLE ====================

    public List<Map<String, Object>> listOrganizerApplications(UserAccount org, Long eventId, Long opportunityId) {
        List<EventOpportunityApplication> apps;
        if (opportunityId != null) {
            EventOpportunity opp = opportunityRepository.findByIdAndOrganizer(opportunityId, org)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event opportunity not found."));
            apps = applicationRepository.findByOpportunityOrderByIdDesc(opp);
        } else {
            apps = applicationRepository.findByOrganizerOrderByIdDesc(org);
        }
        if (eventId != null) {
            apps = apps.stream().filter(a -> a.getEvent().getId().equals(eventId)).toList();
        }
        return apps.stream().map(this::toApplicationMap).toList();
    }

    @Transactional
    public Map<String, Object> updateApplicationStatus(UserAccount org, Long applicationId, Map<String, Object> body) {
        EventOpportunityApplication app = applicationRepository.findByIdAndOrganizer(applicationId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        String nextStatus = strOrDefault(body.get("status"), "").toUpperCase();
        if (!Set.of("SHORTLISTED", "SELECTED", "REJECTED").contains(nextStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid application status. Use SHORTLISTED, SELECTED, or REJECTED.");
        }
        if ("WITHDRAWN".equals(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Professional has already withdrawn this application.");
        }

        String prev = app.getStatus();
        app.setStatus(nextStatus);
        app.setOrganizerNotes(trimOrNull(str(body.get("organizerNotes"))));
        app.setUpdatedAt(LocalDateTime.now());

        if ("SELECTED".equals(nextStatus) && app.getLinkedBookingId() == null) {
            EventOpportunity opp = app.getOpportunity();
            Event ev = app.getEvent();
            UserAccount prof = app.getProfessional();

            if (profBookingRepository.existsByEventAndProfessionalAndStatusNotIn(ev, prof, new ArrayList<>(CLOSED_BOOKING_STATUSES))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "An active booking already exists for this professional on this event.");
            }
            checkProfessionalScheduleConflict(prof.getId(), opp.getEventDate(), opp.getStartTime(), opp.getEndTime(), null);

            BigDecimal agreedFee = nonNegative(
                    toDecimal(body.get("agreedFee"), app.getProposedFee() != null ? app.getProposedFee() : opp.getBudgetMin()),
                    "agreedFee");

            EventProfessionalBooking booking = new EventProfessionalBooking();
            booking.setBookingCode("PBK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
            booking.setOrganizer(org);
            booking.setEvent(ev);
            booking.setProfessional(prof);
            booking.setRequiredCategory(opp.getRequiredCategory());
            booking.setEventDate(opp.getEventDate());
            booking.setStartTime(opp.getStartTime());
            booking.setEndTime(opp.getEndTime());
            booking.setEventLocation(opp.getCity());
            booking.setOfferedFee(agreedFee);
            booking.setRequirements(opp.getTitle() + (opp.getRequiredSkills() != null ? " (" + opp.getRequiredSkills() + ")" : ""));
            booking.setMessage("Selected from Event Opportunity " + opp.getOpportunityCode());
            booking.setStatus("CONFIRMED");
            booking.setCreatedAt(LocalDateTime.now());
            booking.setUpdatedAt(LocalDateTime.now());
            booking.setHistoryLog(nowIso() + " - CONFIRMED via opportunity selection (" + app.getApplicationCode() + ")");
            EventProfessionalBooking savedBooking = profBookingRepository.save(booking);

            app.setLinkedBookingId(savedBooking.getId());
            syncBookingExpense(org, ev, savedBooking, agreedFee);

            if (toBool(body.get("createSchedule"), true) && opp.getStartTime() != null && opp.getEndTime() != null
                    && opp.getEndTime().compareTo(opp.getStartTime()) > 0) {
                createScheduleSlotForBooking(org, ev, prof, opp.getTitle(), opp.getEventDate(), opp.getStartTime(), opp.getEndTime());
            }

            if (toBool(body.get("createContract"), false)) {
                createContractForBooking(org, savedBooking, agreedFee, body);
            }
            if (availabilitySyncService != null) {
                availabilitySyncService.syncForUser(prof);
            }
        }

        EventOpportunityApplication saved = applicationRepository.save(app);
        auditLogService.record(org, "EVENT_APPLICATION_" + nextStatus, MODULE, saved.getId(), prev, nextStatus,
                "Application " + saved.getApplicationCode() + " marked " + nextStatus);

        notificationRepository.save(new VendorNotification(
                saved.getProfessional(),
                "Event Application " + nextStatus + " (" + saved.getApplicationCode() + ")",
                "Organizer " + org.getFullName() + " updated your application for " + saved.getOpportunity().getTitle() + " to " + nextStatus,
                "EVENT_APPLICATION_" + nextStatus,
                saved.getId()
        ));

        return toApplicationMap(saved);
    }

    @Transactional
    public Map<String, Object> createBookingContract(UserAccount org, Long bookingId, Map<String, Object> body) {
        EventProfessionalBooking b = profBookingRepository.findByIdAndOrganizer(bookingId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));

        BigDecimal agreed = nonNegative(
                toDecimal(body.get("agreedAmount"), b.getCounterOfferFee() != null ? b.getCounterOfferFee() : b.getOfferedFee()),
                "agreedAmount");
        if (agreed.compareTo(BigDecimal.ZERO) > 0) {
            b.setOfferedFee(agreed);
            if (b.getCounterOfferFee() != null) {
                b.setCounterOfferFee(agreed);
            }
            b.setUpdatedAt(LocalDateTime.now());
            profBookingRepository.save(b);
        }

        Map<String, Object> contractPayload = new LinkedHashMap<>();
        contractPayload.put("secondPartyId", b.getProfessional().getId());
        contractPayload.put("relatedModule", MODULE);
        contractPayload.put("relatedRecordId", b.getId());
        contractPayload.put("contractType", "EVENT_PROFESSIONAL");
        contractPayload.put("serviceDetails", strOrDefault(body.get("serviceDetails"),
                b.getEvent().getEventName() + " - " + b.getRequiredCategory() + " (" + b.getBookingCode() + ")"));
        contractPayload.put("agreedAmount", agreed);
        contractPayload.put("startDate", b.getEventDate().toString());
        contractPayload.put("endDate", b.getEventDate().toString());
        contractPayload.put("termsAndConditions", strOrDefault(body.get("termsAndConditions"),
                "Standard Entertainment World Event Professional Engagement Contract."));
        contractPayload.put("contractStatus", strOrDefault(body.get("contractStatus"), "SENT"));

        Map<String, Object> contract = contractService.createContract(org, contractPayload);
        BigDecimal advAmt = toDecimal(body.get("advanceAmount"), BigDecimal.ZERO);
        syncEventPaymentAmountsFromContract(org, b, agreed, advAmt);

        Map<String, Object> payment = null;
        if (toBool(body.get("createPaymentRecord"), true) && agreed.compareTo(BigDecimal.ZERO) > 0) {
            List<PlatformPaymentRecord> existingUnsettled = paymentRecordRepository
                    .findByRelatedModuleAndRelatedRecordIdOrderByIdDesc(MODULE, b.getId()).stream()
                    .filter(pr -> !"PAID".equalsIgnoreCase(pr.getPaymentStatus()))
                    .toList();
            if (!existingUnsettled.isEmpty()) {
                PlatformPaymentRecord primary = existingUnsettled.get(0);
                BigDecimal paidSoFar = primary.getPaidAmount() != null ? primary.getPaidAmount() : BigDecimal.ZERO;
                primary.setTotalAmount(agreed);
                if (advAmt.compareTo(BigDecimal.ZERO) > 0) {
                    primary.setAdvanceAmount(advAmt);
                }
                primary.setPendingAmount(agreed.subtract(paidSoFar).max(BigDecimal.ZERO));
                primary.setUpdatedAt(LocalDateTime.now());
                paymentRecordRepository.save(primary);
                payment = toEventPaymentMap(primary, b);
            } else {
                Map<String, Object> payPayload = new LinkedHashMap<>();
                payPayload.put("receiverId", b.getProfessional().getId());
                payPayload.put("relatedModule", MODULE);
                payPayload.put("relatedRecordId", b.getId());
                payPayload.put("totalAmount", agreed);
                payPayload.put("advanceAmount", advAmt);
                payPayload.put("paidAmount", BigDecimal.ZERO);
                payPayload.put("paymentStatus", "PENDING");
                payPayload.put("description", "Event engagement fee for " + b.getBookingCode() + " (" + b.getEvent().getEventName() + ")");
                payment = paymentService.createRecord(org, payPayload);
            }
        }

        notificationRepository.save(new VendorNotification(
                b.getProfessional(),
                "Event Contract Sent (" + b.getBookingCode() + ")",
                org.getFullName() + " issued a contract for " + b.getEvent().getEventName(),
                "EVENT_CONTRACT_SENT",
                b.getId()
        ));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("contract", contract);
        if (payment != null) res.put("payment", payment);
        return res;
    }

    @Transactional
    public Map<String, Object> updateOrganizerBookingLifecycle(UserAccount org, Long bookingId, Map<String, Object> body) {
        EventProfessionalBooking b = profBookingRepository.findByIdAndOrganizer(bookingId, org)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        String action = strOrDefault(body.get("action"), "").toUpperCase();
        String prev = b.getStatus();

        switch (action) {
            case "ACCEPT_COUNTEROFFER" -> {
                if (b.getCounterOfferFee() != null) {
                    b.setOfferedFee(b.getCounterOfferFee());
                }
                b.setStatus("ACCEPTED");
            }
            case "CONFIRM" -> {
                checkProfessionalScheduleConflict(b.getProfessional().getId(), b.getEventDate(), b.getStartTime(), b.getEndTime(), b.getId());
                b.setStatus("CONFIRMED");
                syncBookingExpense(org, b.getEvent(), b, b.getOfferedFee());
            }
            case "COMPLETE" -> b.setStatus("COMPLETED");
            case "CANCEL" -> {
                b.setStatus("CANCELLED");
                removeBookingExpense(org, b.getEvent(), b);
            }
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid action. Use ACCEPT_COUNTEROFFER, CONFIRM, COMPLETE, or CANCEL.");
        }

        b.setUpdatedAt(LocalDateTime.now());
        String note = trimOrNull(str(body.get("note")));
        String entry = nowIso() + " - Organizer " + action + (note != null ? " (" + note + ")" : "");
        b.setHistoryLog(b.getHistoryLog() == null ? entry : b.getHistoryLog() + "\n" + entry);
        EventProfessionalBooking saved = profBookingRepository.save(b);
        if (availabilitySyncService != null && saved.getProfessional() != null) {
            availabilitySyncService.syncForUser(saved.getProfessional());
        }

        auditLogService.record(org, "EVENT_BOOKING_" + action, MODULE, saved.getId(), prev, saved.getStatus(),
                "Organizer updated booking " + saved.getBookingCode() + " to " + saved.getStatus());

        notificationRepository.save(new VendorNotification(
                saved.getProfessional(),
                "Event Booking " + saved.getStatus() + " (" + saved.getBookingCode() + ")",
                org.getFullName() + " updated booking for " + saved.getEvent().getEventName() + " to " + saved.getStatus(),
                "PROF_BOOKING_" + saved.getStatus(),
                saved.getId()
        ));

        return toBookingMap(saved);
    }

    // ==================== PROFESSIONAL (UserRole.ACTOR): EVENTS PORTAL ====================

    public Map<String, Object> getProfessionalEventsSummary(UserAccount prof) {
        LocalDate today = LocalDate.now();
        long openOpps = opportunityRepository.findByStatusOrderByIdDesc("PUBLISHED").stream()
                .filter(o -> o.getApplicationDeadline() == null || !o.getApplicationDeadline().isBefore(today))
                .filter(o -> !"CANCELLED".equalsIgnoreCase(o.getEvent().getStatus()))
                .count();
        List<EventOpportunityApplication> apps = applicationRepository.findByProfessionalOrderByIdDesc(prof);
        List<EventProfessionalBooking> bookings = profBookingRepository.findByProfessionalOrderByIdDesc(prof);
        long pendingInvites = bookings.stream().filter(b -> "PENDING".equalsIgnoreCase(b.getStatus())).count();
        long confirmedAssignments = bookings.stream().filter(b -> Set.of("ACCEPTED", "CONFIRMED").contains(b.getStatus())).count();
        long eventContracts = contractRepository.findByPartyId(prof.getId()).stream()
                .filter(c -> MODULE.equalsIgnoreCase(c.getRelatedModule())).count();
        long eventPayments = paymentRecordRepository.findByParticipantId(prof.getId()).stream()
                .filter(p -> MODULE.equalsIgnoreCase(p.getRelatedModule())).count();

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("openOpportunities", openOpps);
        summary.put("myApplications", apps.size());
        summary.put("pendingInvitations", pendingInvites);
        summary.put("confirmedAssignments", confirmedAssignments);
        summary.put("eventContracts", eventContracts);
        summary.put("eventPayments", eventPayments);
        return summary;
    }

    public List<Map<String, Object>> listPublishedOpportunities(UserAccount prof, String category, String city, String q) {
        LocalDate today = LocalDate.now();
        String catNorm = norm(category);
        String cityNorm = norm(city);
        String qNorm = norm(q);

        Map<Long, EventOpportunityApplication> myAppsByOpp = new HashMap<>();
        for (EventOpportunityApplication a : applicationRepository.findByProfessionalOrderByIdDesc(prof)) {
            if (!"WITHDRAWN".equals(a.getStatus())) {
                myAppsByOpp.putIfAbsent(a.getOpportunity().getId(), a);
            }
        }

        return opportunityRepository.findByStatusOrderByIdDesc("PUBLISHED").stream()
                .filter(o -> o.getApplicationDeadline() == null || !o.getApplicationDeadline().isBefore(today))
                .filter(o -> !"CANCELLED".equalsIgnoreCase(o.getEvent().getStatus()))
                .filter(o -> catNorm.isEmpty() || containsIgnoreCase(o.getRequiredCategory(), catNorm))
                .filter(o -> cityNorm.isEmpty() || containsIgnoreCase(o.getCity(), cityNorm))
                .filter(o -> qNorm.isEmpty()
                        || containsIgnoreCase(o.getTitle(), qNorm)
                        || containsIgnoreCase(o.getEvent().getEventName(), qNorm)
                        || containsIgnoreCase(o.getRequiredCategory(), qNorm)
                        || containsIgnoreCase(o.getRequiredSkills(), qNorm)
                        || containsIgnoreCase(o.getDescription(), qNorm))
                .map(o -> toOpportunityMap(o, myAppsByOpp.get(o.getId())))
                .toList();
    }

    @Transactional
    public Map<String, Object> applyToOpportunity(UserAccount prof, Long opportunityId, Map<String, Object> body) {
        EventOpportunity opp = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event opportunity not found."));
        if (!"PUBLISHED".equalsIgnoreCase(opp.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This event opportunity is no longer open for applications.");
        }
        if (opp.getApplicationDeadline() != null && opp.getApplicationDeadline().isBefore(LocalDate.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The application deadline for this opportunity has passed.");
        }
        if (applicationRepository.existsByOpportunityAndProfessionalAndStatusNot(opp, prof, "WITHDRAWN")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already applied to this event opportunity.");
        }
        if (planGuardService != null) {
            planGuardService.requireProjectApplicationSlot(prof);
        }

        BigDecimal proposedFee = nonNegative(
                toDecimal(body.get("proposedFee"), opp.getBudgetMin()), "proposedFee");

        EventOpportunityApplication app = new EventOpportunityApplication();
        app.setApplicationCode("EOA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        app.setOpportunity(opp);
        app.setEvent(opp.getEvent());
        app.setOrganizer(opp.getOrganizer());
        app.setProfessional(prof);
        app.setProposedFee(proposedFee);
        app.setPitchMessage(trimOrNull(str(body.get("pitchMessage"))));
        app.setPortfolioNote(trimOrNull(str(body.get("portfolioNote"))));
        app.setStatus("APPLIED");
        app.setCreatedAt(LocalDateTime.now());
        app.setUpdatedAt(LocalDateTime.now());

        EventOpportunityApplication saved = applicationRepository.save(app);
        auditLogService.record(prof, "APPLY_EVENT_OPPORTUNITY", MODULE, saved.getId(), null, "APPLIED",
                prof.getFullName() + " applied to " + opp.getOpportunityCode() + " (" + opp.getTitle() + ")");

        notificationRepository.save(new VendorNotification(
                opp.getOrganizer(),
                "New Event Application (" + saved.getApplicationCode() + ")",
                prof.getFullName() + " applied for " + opp.getTitle() + " on " + opp.getEvent().getEventName(),
                "EVENT_APPLICATION_NEW",
                saved.getId()
        ));

        return toApplicationMap(saved);
    }

    public List<Map<String, Object>> listMyApplications(UserAccount prof) {
        return applicationRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .map(this::toApplicationMap).toList();
    }

    @Transactional
    public Map<String, Object> withdrawApplication(UserAccount prof, Long applicationId) {
        EventOpportunityApplication app = applicationRepository.findByIdAndProfessional(applicationId, prof)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Application not found."));
        if (!Set.of("APPLIED", "SHORTLISTED").contains(app.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot withdraw an application with status " + app.getStatus());
        }
        String prev = app.getStatus();
        app.setStatus("WITHDRAWN");
        app.setUpdatedAt(LocalDateTime.now());
        EventOpportunityApplication saved = applicationRepository.save(app);

        auditLogService.record(prof, "WITHDRAW_EVENT_APPLICATION", MODULE, saved.getId(), prev, "WITHDRAWN",
                prof.getFullName() + " withdrew application " + saved.getApplicationCode());

        notificationRepository.save(new VendorNotification(
                saved.getOrganizer(),
                "Application Withdrawn (" + saved.getApplicationCode() + ")",
                prof.getFullName() + " withdrew their application for " + saved.getOpportunity().getTitle(),
                "EVENT_APPLICATION_WITHDRAWN",
                saved.getId()
        ));
        return toApplicationMap(saved);
    }

    public List<Map<String, Object>> listProfessionalInvitations(UserAccount prof) {
        return profBookingRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .map(this::toBookingMap).toList();
    }

    @Transactional
    public Map<String, Object> respondToInvitation(UserAccount prof, Long bookingId, Map<String, Object> body) {
        EventProfessionalBooking b = profBookingRepository.findByIdAndProfessional(bookingId, prof)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Event invitation not found."));
        String action = strOrDefault(body.get("action"), "").toUpperCase();
        if (!Set.of("ACCEPT", "DECLINE", "COUNTEROFFER").contains(action)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid action. Use ACCEPT, DECLINE, or COUNTEROFFER.");
        }
        if (CLOSED_BOOKING_STATUSES.contains(b.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot respond to a booking in status " + b.getStatus());
        }

        String prev = b.getStatus();
        switch (action) {
            case "ACCEPT" -> {
                checkProfessionalScheduleConflict(prof.getId(), b.getEventDate(), b.getStartTime(), b.getEndTime(), b.getId());
                b.setStatus("CONFIRMED");
                syncBookingExpense(b.getOrganizer(), b.getEvent(), b,
                        b.getCounterOfferFee() != null ? b.getCounterOfferFee() : b.getOfferedFee());
            }
            case "DECLINE" -> {
                b.setStatus("REJECTED");
                removeBookingExpense(b.getOrganizer(), b.getEvent(), b);
            }
            case "COUNTEROFFER" -> {
                BigDecimal counter = positive(
                        toDecimal(body.get("counterOfferFee"), BigDecimal.ZERO), "counterOfferFee");
                b.setCounterOfferFee(counter);
                b.setStatus("COUNTEROFFER");
            }
        }

        b.setUpdatedAt(LocalDateTime.now());
        String note = trimOrNull(str(body.get("note")));
        String entry = nowIso() + " - Professional " + action + (note != null ? " (" + note + ")" : "");
        b.setHistoryLog(b.getHistoryLog() == null ? entry : b.getHistoryLog() + "\n" + entry);
        EventProfessionalBooking saved = profBookingRepository.save(b);
        if (availabilitySyncService != null && saved.getProfessional() != null) {
            availabilitySyncService.syncForUser(saved.getProfessional());
        }

        auditLogService.record(prof, "PROF_EVENT_INVITE_" + action, MODULE, saved.getId(), prev, saved.getStatus(),
                prof.getFullName() + " responded " + action + " to booking " + saved.getBookingCode());

        notificationRepository.save(new VendorNotification(
                saved.getOrganizer(),
                "Professional " + action + " (" + saved.getBookingCode() + ")",
                prof.getFullName() + " responded " + action + " for " + saved.getEvent().getEventName(),
                "PROF_BOOKING_" + saved.getStatus(),
                saved.getId()
        ));

        return toBookingMap(saved);
    }

    public Map<String, Object> listProfessionalAssignments(UserAccount prof) {
        List<Map<String, Object>> bookings = profBookingRepository.findByProfessionalOrderByIdDesc(prof).stream()
                .filter(b -> Set.of("ACCEPTED", "CONFIRMED", "COMPLETED").contains(b.getStatus()))
                .map(this::toBookingMap)
                .toList();
        List<Map<String, Object>> schedules = scheduleRepository.findByAssignedProfessionalIdOrderByScheduleDateAscStartTimeAsc(prof.getId())
                .stream()
                .map(s -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", s.getId());
                    m.put("eventId", s.getEvent().getId());
                    m.put("eventName", s.getEvent().getEventName());
                    m.put("organizerName", s.getOrganizer().getFullName());
                    m.put("title", s.getTitle());
                    m.put("scheduleDate", s.getScheduleDate() != null ? s.getScheduleDate().toString() : null);
                    m.put("startTime", s.getStartTime());
                    m.put("endTime", s.getEndTime());
                    m.put("description", s.getDescription());
                    m.put("status", s.getStatus());
                    return m;
                }).toList();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("bookings", bookings);
        out.put("schedules", schedules);
        return out;
    }

    public List<Map<String, Object>> listProfessionalEventContracts(UserAccount prof) {
        return contractService.listForUser(prof, null, null).stream()
                .filter(c -> {
                    String mod = c.get("relatedModule") == null ? "" : String.valueOf(c.get("relatedModule")).trim().toUpperCase(Locale.ROOT);
                    String type = c.get("contractType") == null ? "" : String.valueOf(c.get("contractType")).trim().toUpperCase(Locale.ROOT);
                    return mod.startsWith("EVENT") || type.startsWith("EVENT");
                })
                .toList();
    }

    public List<Map<String, Object>> listProfessionalEventNotifications(UserAccount prof) {
        return notificationRepository.findByRecipientOrderByCreatedAtDesc(prof).stream()
                .filter(n -> {
                    String t = n.getType() != null ? n.getType() : "";
                    return t.startsWith("PROF_BOOKING_") || t.startsWith("EVENT_");
                })
                .limit(30)
                .map(n -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", n.getId());
                    m.put("title", n.getTitle());
                    m.put("message", n.getMessage());
                    m.put("type", n.getType());
                    m.put("referenceId", n.getReferenceId());
                    m.put("read", n.isReadFlag());
                    m.put("createdAt", n.getCreatedAt() != null ? n.getCreatedAt().toString() : null);
                    return m;
                }).toList();
    }

    // ==================== HELPERS ====================

    private void notifyMatchingProfessionals(EventOpportunity opp) {
        String cat = norm(opp.getRequiredCategory());
        userAccountRepository.findByRoleInOrderByIdDesc(List.of(UserRole.ACTOR)).stream()
                .filter(u -> !u.isSuspended() && u.getVerificationStatus() == VerificationStatus.APPROVED)
                .filter(u -> cat.isEmpty() || containsIgnoreCase(u.getProfessionalCategory(), cat)
                        || containsIgnoreCase(u.getPortfolioOrBio(), cat))
                .limit(25)
                .forEach(prof -> notificationRepository.save(new VendorNotification(
                        prof,
                        "New Event Opportunity: " + opp.getTitle(),
                        opp.getOrganizer().getFullName() + " posted an opportunity for " + opp.getRequiredCategory()
                                + " on " + opp.getEventDate() + " in " + opp.getCity(),
                        "EVENT_OPPORTUNITY_NEW",
                        opp.getId()
                )));
    }

    private void checkProfessionalScheduleConflict(Long profId, LocalDate date, String startTime, String endTime, Long excludeBookingId) {
        if (profId == null || date == null) return;
        List<EventScheduleItem> slots = scheduleRepository.findByAssignedProfessionalIdAndScheduleDate(profId, date);
        for (EventScheduleItem s : slots) {
            if (timesOverlap(startTime, endTime, s.getStartTime(), s.getEndTime())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Schedule conflict: professional already has an event slot (" + s.getStartTime() + "-" + s.getEndTime() + ") on " + date);
            }
        }
        userAccountRepository.findById(profId).ifPresent(prof -> {
            if (availabilitySyncService != null) {
                String excludeKey = excludeBookingId != null ? "EVENT_BK:" + excludeBookingId : null;
                Map<String, Object> calCheck = availabilitySyncService.checkConflictExcludingSource(prof, date, excludeKey);
                if (!Boolean.TRUE.equals(calCheck.get("available"))) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            String.valueOf(calCheck.getOrDefault("reason", "Professional is already booked or unavailable on " + date)));
                }
            }
            for (EventProfessionalBooking existing : profBookingRepository.findByProfessionalOrderByIdDesc(prof)) {
                if (excludeBookingId != null && existing.getId().equals(excludeBookingId)) continue;
                if (!Set.of("ACCEPTED", "CONFIRMED").contains(existing.getStatus())) continue;
                if (date.equals(existing.getEventDate()) && timesOverlap(startTime, endTime, existing.getStartTime(), existing.getEndTime())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT,
                            "Booking conflict: professional already has a confirmed event booking (" + existing.getBookingCode() + ") on " + date);
                }
            }
        });
    }

    private void syncBookingExpense(UserAccount org, Event ev, EventProfessionalBooking b, BigDecimal amount) {
        String tag = PBK_TAG_PREFIX + b.getBookingCode() + "]";
        List<EventExpense> expenses = expenseRepository.findByEventAndOrganizerOrderByIdDesc(ev, org);
        EventExpense match = expenses.stream()
                .filter(ex -> ex.getNotes() != null && ex.getNotes().contains(tag))
                .findFirst()
                .orElse(null);

        if (match == null) {
            match = new EventExpense();
            match.setOrganizer(org);
            match.setEvent(ev);
            match.setCategory("Professional Booking");
            match.setCreatedAt(LocalDateTime.now());
        }
        match.setTitle(b.getProfessional().getFullName() + " (" + b.getRequiredCategory() + ")");
        match.setEstimatedAmount(amount);
        match.setActualAmount(amount);
        match.setNotes(tag + " Synced from booking " + b.getBookingCode());
        expenseRepository.save(match);
    }

    private void removeBookingExpense(UserAccount org, Event ev, EventProfessionalBooking b) {
        String tag = PBK_TAG_PREFIX + b.getBookingCode() + "]";
        expenseRepository.findByEventAndOrganizerOrderByIdDesc(ev, org).stream()
                .filter(ex -> ex.getNotes() != null && ex.getNotes().contains(tag))
                .forEach(expenseRepository::delete);
    }

    private void createScheduleSlotForBooking(UserAccount org, Event ev, UserAccount prof, String title,
                                              LocalDate date, String start, String end) {
        EventScheduleItem item = new EventScheduleItem();
        item.setOrganizer(org);
        item.setEvent(ev);
        item.setTitle(title + " - " + prof.getFullName());
        item.setScheduleDate(date);
        item.setStartTime(start);
        item.setEndTime(end);
        item.setAssignedProfessionalId(prof.getId());
        item.setAssignedProfessionalName(prof.getFullName());
        item.setDescription("Auto-scheduled from confirmed Phase 6 opportunity selection");
        item.setStatus("PLANNED");
        item.setSortOrder(0);
        item.setCreatedAt(LocalDateTime.now());
        scheduleRepository.save(item);
    }

    private void createContractForBooking(UserAccount org, EventProfessionalBooking b, BigDecimal agreed, Map<String, Object> body) {
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("secondPartyId", b.getProfessional().getId());
        payload.put("relatedModule", MODULE);
        payload.put("relatedRecordId", b.getId());
        payload.put("contractType", "EVENT_PROFESSIONAL");
        payload.put("serviceDetails", b.getEvent().getEventName() + " - " + b.getRequiredCategory() + " (" + b.getBookingCode() + ")");
        payload.put("agreedAmount", agreed);
        payload.put("startDate", b.getEventDate().toString());
        payload.put("endDate", b.getEventDate().toString());
        payload.put("termsAndConditions", strOrDefault(body.get("termsAndConditions"),
                "Standard Entertainment World Event Professional Engagement Contract."));
        payload.put("contractStatus", "SENT");
        contractService.createContract(org, payload);
        if (agreed != null && agreed.compareTo(BigDecimal.ZERO) > 0) {
            b.setOfferedFee(agreed);
            if (b.getCounterOfferFee() != null) {
                b.setCounterOfferFee(agreed);
            }
            profBookingRepository.save(b);
            syncEventPaymentAmountsFromContract(org, b, agreed, toDecimal(body.get("advanceAmount"), BigDecimal.ZERO));
        }
    }

    private void syncEventPaymentAmountsFromContract(UserAccount org, EventProfessionalBooking b, BigDecimal agreed, BigDecimal advAmt) {
        if (eventPaymentRecordRepository == null || b == null || b.getBookingCode() == null || agreed == null || agreed.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        eventPaymentRecordRepository.findFirstByBookingReferenceIgnoreCaseOrderByIdDesc(b.getBookingCode()).ifPresent(ep -> {
            if (ep.getOrganizer() != null && Objects.equals(ep.getOrganizer().getId(), org.getId())) {
                BigDecimal paid = ep.getPaidAmount() != null ? ep.getPaidAmount() : BigDecimal.ZERO;
                ep.setBookingAmount(agreed);
                if (advAmt != null && advAmt.compareTo(BigDecimal.ZERO) > 0) {
                    ep.setAdvanceAmount(advAmt);
                }
                ep.setRemainingBalance(agreed.subtract(paid).max(BigDecimal.ZERO));
                ep.setUpdatedAt(LocalDateTime.now());
                eventPaymentRecordRepository.save(ep);
            }
        });
    }

    private Map<String, Object> toOpportunityMap(EventOpportunity o, EventOpportunityApplication myApp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", o.getId());
        m.put("opportunityCode", o.getOpportunityCode());
        m.put("eventId", o.getEvent().getId());
        m.put("eventName", o.getEvent().getEventName());
        m.put("eventType", o.getEvent().getEventType());
        m.put("organizerId", o.getOrganizer().getId());
        m.put("organizerName", o.getOrganizer().getFullName());
        m.put("title", o.getTitle());
        m.put("requiredCategory", o.getRequiredCategory());
        m.put("requiredSkills", o.getRequiredSkills());
        m.put("city", o.getCity());
        m.put("locationDetails", o.getLocationDetails());
        m.put("eventDate", o.getEventDate() != null ? o.getEventDate().toString() : null);
        m.put("startTime", o.getStartTime());
        m.put("endTime", o.getEndTime());
        m.put("budgetMin", o.getBudgetMin());
        m.put("budgetMax", o.getBudgetMax());
        m.put("slotsAvailable", o.getSlotsAvailable());
        m.put("applicationDeadline", o.getApplicationDeadline() != null ? o.getApplicationDeadline().toString() : null);
        m.put("description", o.getDescription());
        m.put("status", o.getStatus());
        m.put("applicationCount", applicationRepository.countByOpportunity(o));
        m.put("alreadyApplied", myApp != null);
        m.put("myApplicationId", myApp != null ? myApp.getId() : null);
        m.put("myApplicationStatus", myApp != null ? myApp.getStatus() : null);
        m.put("createdAt", o.getCreatedAt() != null ? o.getCreatedAt().toString() : null);
        m.put("imageUrl", EventManagementService.resolveCoverUrl(o.getEvent()));
        m.put("photos", EventManagementService.toPhotoUrls(o.getEvent()));
        m.put("videos", EventManagementService.toVideoUrls(o.getEvent()));
        return m;
    }

    private Map<String, Object> toApplicationMap(EventOpportunityApplication a) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("applicationCode", a.getApplicationCode());
        m.put("opportunityId", a.getOpportunity().getId());
        m.put("opportunityCode", a.getOpportunity().getOpportunityCode());
        m.put("opportunityTitle", a.getOpportunity().getTitle());
        m.put("requiredCategory", a.getOpportunity().getRequiredCategory());
        m.put("eventId", a.getEvent().getId());
        m.put("eventName", a.getEvent().getEventName());
        m.put("eventDate", a.getOpportunity().getEventDate() != null ? a.getOpportunity().getEventDate().toString() : null);
        m.put("city", a.getOpportunity().getCity());
        m.put("organizerId", a.getOrganizer().getId());
        m.put("organizerName", a.getOrganizer().getFullName());
        m.put("professionalId", a.getProfessional().getId());
        m.put("professionalName", a.getProfessional().getFullName());
        m.put("professionalCategory", a.getProfessional().getProfessionalCategory());
        m.put("professionalCity", a.getProfessional().getCity());
        m.put("experienceCategory", a.getProfessional().getExperienceCategory());
        m.put("proposedFee", a.getProposedFee());
        m.put("pitchMessage", a.getPitchMessage());
        m.put("portfolioNote", a.getPortfolioNote());
        m.put("status", a.getStatus());
        m.put("organizerNotes", a.getOrganizerNotes());
        m.put("linkedBookingId", a.getLinkedBookingId());
        m.put("createdAt", a.getCreatedAt() != null ? a.getCreatedAt().toString() : null);
        return m;
    }

    private Map<String, Object> toBookingMap(EventProfessionalBooking b) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", b.getId());
        m.put("bookingCode", b.getBookingCode());
        m.put("eventId", b.getEvent().getId());
        m.put("eventName", b.getEvent().getEventName());
        m.put("organizerId", b.getOrganizer().getId());
        m.put("organizerName", b.getOrganizer().getFullName());
        m.put("professionalId", b.getProfessional().getId());
        m.put("professionalName", b.getProfessional().getFullName());
        m.put("requiredCategory", b.getRequiredCategory());
        m.put("eventDate", b.getEventDate() != null ? b.getEventDate().toString() : null);
        m.put("startTime", b.getStartTime());
        m.put("endTime", b.getEndTime());
        m.put("eventLocation", b.getEventLocation());
        m.put("offeredFee", b.getOfferedFee());
        m.put("counterOfferFee", b.getCounterOfferFee());
        m.put("requirements", b.getRequirements());
        m.put("message", b.getMessage());
        m.put("status", b.getStatus());
        m.put("historyLog", b.getHistoryLog());
        m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : null);
        m.put("imageUrl", EventManagementService.resolveCoverUrl(b.getEvent()));
        m.put("photos", EventManagementService.toPhotoUrls(b.getEvent()));
        m.put("videos", EventManagementService.toVideoUrls(b.getEvent()));
        return m;
    }

    private String requireNonBlank(String val, String field) {
        if (val == null || val.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " is required.");
        }
        return val.trim();
    }

    // ==================== EVENT -> PROFESSIONAL PAYMENTS ====================

    @Transactional(readOnly = true)
    public Map<String, Object> listOrganizerEventPayments(UserAccount org) {
        List<EventProfessionalBooking> bookings = profBookingRepository.findByOrganizerOrderByIdDesc(org);
        Map<Long, EventProfessionalBooking> bookingById = new HashMap<>();
        for (EventProfessionalBooking b : bookings) {
            bookingById.put(b.getId(), b);
        }

        List<PlatformContract> orgContracts = contractRepository.findByPartyId(org.getId()).stream()
                .filter(c -> c.getFirstParty() != null && Objects.equals(c.getFirstParty().getId(), org.getId()))
                .filter(c -> c.getRelatedModule() != null && c.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("EVENT"))
                .toList();
        Map<Long, PlatformContract> contractByBookingId = new HashMap<>();
        Map<Long, PlatformContract> contractByProId = new HashMap<>();
        for (PlatformContract c : orgContracts) {
            if (c.getRelatedRecordId() != null && !contractByBookingId.containsKey(c.getRelatedRecordId())) {
                contractByBookingId.put(c.getRelatedRecordId(), c);
            }
            if (c.getSecondParty() != null && !contractByProId.containsKey(c.getSecondParty().getId())) {
                contractByProId.put(c.getSecondParty().getId(), c);
            }
        }

        List<PlatformPaymentRecord> raw = paymentRecordRepository.findByParticipantId(org.getId()).stream()
                .filter(p -> p.getPayer() != null && Objects.equals(p.getPayer().getId(), org.getId()))
                .filter(p -> p.getRelatedModule() != null && p.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("EVENT"))
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();

        BigDecimal paidInr = BigDecimal.ZERO;
        BigDecimal pendingInr = BigDecimal.ZERO;
        List<Map<String, Object>> payments = new ArrayList<>();
        Map<Long, List<Map<String, Object>>> paymentsByBookingId = new HashMap<>();

        for (PlatformPaymentRecord p : raw) {
            BigDecimal total = p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO;
            BigDecimal paid = p.getPaidAmount() != null ? p.getPaidAmount() : BigDecimal.ZERO;
            BigDecimal pending = p.getPendingAmount() != null ? p.getPendingAmount() : total.subtract(paid).max(BigDecimal.ZERO);
            paidInr = paidInr.add(paid);
            pendingInr = pendingInr.add(pending);

            EventProfessionalBooking bk = p.getRelatedRecordId() != null ? bookingById.get(p.getRelatedRecordId()) : null;
            PlatformContract ct = bk != null
                    ? (contractByBookingId.get(bk.getId()) != null ? contractByBookingId.get(bk.getId()) : (bk.getProfessional() != null ? contractByProId.get(bk.getProfessional().getId()) : null))
                    : (p.getReceiver() != null ? contractByProId.get(p.getReceiver().getId()) : null);
            Map<String, Object> row = toEventPaymentMap(p, bk);
            row.put("contractSigned", isContractSigned(ct));
            row.put("contractStatus", ct != null ? ct.getContractStatus() : null);
            payments.add(row);
            if (p.getRelatedRecordId() != null) {
                paymentsByBookingId.computeIfAbsent(p.getRelatedRecordId(), k -> new ArrayList<>()).add(row);
            }
        }

        List<Map<String, Object>> bookingOptions = new ArrayList<>();
        List<Map<String, Object>> agreements = new ArrayList<>();
        for (EventProfessionalBooking b : bookings) {
            String st = b.getStatus() == null ? "" : b.getStatus().trim().toUpperCase(Locale.ROOT);
            if (!"ACCEPTED".equals(st) && !"CONFIRMED".equals(st) && !"COMPLETED".equals(st)) continue;

            Long proId = b.getProfessional() != null ? b.getProfessional().getId() : null;
            PlatformContract ct = contractByBookingId.get(b.getId());
            if (ct == null && proId != null) ct = contractByProId.get(proId);
            boolean signed = isContractSigned(ct);

            BigDecimal agreedFee = b.getCounterOfferFee() != null ? b.getCounterOfferFee() : (b.getOfferedFee() != null ? b.getOfferedFee() : BigDecimal.ZERO);
            BigDecimal contractedAmt = ct != null && ct.getAgreedAmount() != null ? ct.getAgreedAmount() : agreedFee;
            List<Map<String, Object>> bkPayments = paymentsByBookingId.getOrDefault(b.getId(), List.of());
            BigDecimal bkPaid = bkPayments.stream()
                    .map(pm -> pm.get("paidAmount") instanceof BigDecimal bd ? bd : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal bkPending = contractedAmt.subtract(bkPaid).max(BigDecimal.ZERO);

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("bookingId", b.getId());
            m.put("bookingCode", b.getBookingCode());
            m.put("eventId", b.getEvent() != null ? b.getEvent().getId() : null);
            m.put("eventName", b.getEvent() != null ? b.getEvent().getEventName() : "Event");
            m.put("eventDate", b.getEventDate() != null ? b.getEventDate().toString() : "");
            m.put("professionalId", proId);
            m.put("professionalName", b.getProfessional() != null ? b.getProfessional().getFullName() : "Professional");
            m.put("professionalEmail", b.getProfessional() != null ? b.getProfessional().getEmail() : "");
            m.put("requiredCategory", b.getRequiredCategory());
            m.put("agreedFee", agreedFee);
            m.put("status", b.getStatus());
            m.put("contractId", ct != null ? ct.getId() : null);
            m.put("contractNumber", ct != null ? ct.getContractNumber() : null);
            m.put("contractStatus", ct != null ? ct.getContractStatus() : null);
            m.put("contractSigned", signed);
            m.put("signedAt", ct != null && ct.getAcceptedAt() != null ? ct.getAcceptedAt().toString() : "");
            m.put("contractedInr", contractedAmt);
            m.put("paidInr", bkPaid);
            m.put("pendingInr", bkPending);
            m.put("payments", bkPayments);
            bookingOptions.add(m);
            agreements.add(m);
        }

        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("totalEntries", payments.size());
        summary.put("paidInr", paidInr);
        summary.put("pendingInr", pendingInr);
        summary.put("totalInr", paidInr.add(pendingInr));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("payments", payments);
        out.put("summary", summary);
        out.put("bookings", bookingOptions);
        out.put("agreements", agreements);
        return out;
    }

    @Transactional
    public Map<String, Object> createOrganizerEventPayment(UserAccount org, Map<String, Object> body) {
        Long bookingId = toLong(body.get("bookingId"));
        EventProfessionalBooking bk = null;
        Long receiverId = toLong(body.get("receiverId"));
        Long relatedRecordId = toLong(body.get("relatedRecordId"));

        if (bookingId != null) {
            bk = profBookingRepository.findByIdAndOrganizer(bookingId, org)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
            receiverId = bk.getProfessional().getId();
            relatedRecordId = bk.getId();
        }
        if (receiverId == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "bookingId or receiverId is required.");
        }
        if (relatedRecordId == null) {
            relatedRecordId = receiverId;
        }
        requireSignedEventContract(org, receiverId, bookingId);

        BigDecimal defaultFee = BigDecimal.ZERO;
        if (bk != null) {
            final Long bkId = bk.getId();
            BigDecimal contractedFee = contractRepository.findByPartyId(org.getId()).stream()
                    .filter(c -> MODULE.equalsIgnoreCase(c.getRelatedModule()) && Objects.equals(c.getRelatedRecordId(), bkId))
                    .map(c -> c.getAgreedAmount() != null ? c.getAgreedAmount() : BigDecimal.ZERO)
                    .filter(a -> a.compareTo(BigDecimal.ZERO) > 0)
                    .findFirst()
                    .orElse(BigDecimal.ZERO);
            defaultFee = contractedFee.compareTo(BigDecimal.ZERO) > 0
                    ? contractedFee
                    : (bk.getCounterOfferFee() != null ? bk.getCounterOfferFee() : bk.getOfferedFee());
        }
        BigDecimal totalAmount = toDecimal(body.get("totalAmount"),
                toDecimal(body.get("amountInr"), defaultFee));
        if (totalAmount == null || totalAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Amount must be greater than zero.");
        }

        String status = strOrDefault(body.get("paymentStatus"), "PENDING").toUpperCase(Locale.ROOT);
        BigDecimal advAmount = toDecimal(body.get("advanceAmount"), BigDecimal.ZERO);
        BigDecimal paidAmount = toDecimal(body.get("paidAmount"), null);
        if (paidAmount == null) {
            if ("PAID".equals(status)) {
                paidAmount = totalAmount;
            } else if ("ADVANCE_PAID".equals(status)) {
                paidAmount = advAmount.compareTo(BigDecimal.ZERO) > 0 ? advAmount : totalAmount;
            } else {
                paidAmount = BigDecimal.ZERO;
            }
        }

        if (bk != null && defaultFee != null && defaultFee.compareTo(BigDecimal.ZERO) > 0) {
            BigDecimal alreadyPaid = paymentRecordRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc(MODULE, bk.getId()).stream()
                    .map(p -> p.getPaidAmount() != null ? p.getPaidAmount() : BigDecimal.ZERO)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal gstAllowance = alreadyPaid.compareTo(BigDecimal.ZERO) == 0
                    ? defaultFee.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal remAllowed = defaultFee.add(gstAllowance).subtract(alreadyPaid).max(BigDecimal.ZERO);
            if (remAllowed.compareTo(BigDecimal.ZERO) == 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Payment is already completed for the full contracted fee (₹" + defaultFee + ").");
            }
            if (paidAmount.compareTo(remAllowed) > 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Payment amount (₹" + paidAmount + ") exceeds the remaining contract balance"
                                + (gstAllowance.compareTo(BigDecimal.ZERO) > 0 ? " with 18% GST" : "")
                                + " (₹" + remAllowed + ").");
            }
        }

        String title = strOrDefault(body.get("title"),
                strOrDefault(body.get("description"),
                        bk != null ? ("Event Fee: " + bk.getEvent().getEventName() + " (" + bk.getBookingCode() + ")") : "Event Professional Fee"));
        String notes = strOrDefault(body.get("notes"), "");
        String desc = notes.isBlank() ? title : (title + " — " + notes);

        if (bk != null) {
            List<PlatformPaymentRecord> existingUnsettled = paymentRecordRepository.findByRelatedModuleAndRelatedRecordIdOrderByIdDesc(MODULE, bk.getId()).stream()
                    .filter(pr -> pr.getPayer() != null && Objects.equals(pr.getPayer().getId(), org.getId()))
                    .filter(pr -> !"PAID".equalsIgnoreCase(pr.getPaymentStatus()))
                    .toList();
            if (!existingUnsettled.isEmpty()) {
                PlatformPaymentRecord primary = existingUnsettled.stream()
                        .filter(pr -> pr.getPaidAmount() != null && pr.getPaidAmount().compareTo(BigDecimal.ZERO) > 0)
                        .findFirst()
                        .orElse(existingUnsettled.get(0));
                if (paidAmount.compareTo(BigDecimal.ZERO) == 0) {
                    return toEventPaymentMap(primary, bk);
                }
                Map<String, Object> upd = new LinkedHashMap<>();
                upd.put("incremental", true);
                upd.put("paidAmount", paidAmount);
                upd.put("paymentStatus", status);
                if ("ADVANCE_PAID".equals(status)) {
                    upd.put("paymentType", "ADVANCE");
                } else if ("PARTIALLY_PAID".equals(status)) {
                    upd.put("paymentType", "PARTIAL");
                } else if ("PAID".equals(status)) {
                    upd.put("paymentType", "FULL");
                }
                upd.put("paymentMethod", strOrDefault(body.get("paymentMethod"), "UPI"));
                upd.put("paymentDate", strOrDefault(body.get("paymentDate"), LocalDate.now().toString()));
                if (!notes.isBlank()) {
                    upd.put("notes", notes);
                }
                Map<String, Object> updated = updateOrganizerEventPayment(org, primary.getId(), upd);
                for (PlatformPaymentRecord dup : existingUnsettled) {
                    if (!Objects.equals(dup.getId(), primary.getId())
                            && "PENDING".equalsIgnoreCase(dup.getPaymentStatus())
                            && (dup.getPaidAmount() == null || dup.getPaidAmount().compareTo(BigDecimal.ZERO) == 0)) {
                        paymentRecordRepository.delete(dup);
                    }
                }
                updated.put("eventName", bk.getEvent() != null ? bk.getEvent().getEventName() : "Event");
                updated.put("bookingCode", bk.getBookingCode());
                return updated;
            }
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("receiverId", receiverId);
        payload.put("relatedModule", MODULE);
        payload.put("relatedRecordId", relatedRecordId);
        payload.put("totalAmount", totalAmount);
        payload.put("advanceAmount", advAmount);
        payload.put("paidAmount", paidAmount);
        payload.put("paymentStatus", status);
        payload.put("paymentMethod", strOrDefault(body.get("paymentMethod"), "UPI"));
        payload.put("paymentDate", strOrDefault(body.get("paymentDate"), LocalDate.now().toString()));
        payload.put("description", desc.length() > 500 ? desc.substring(0, 500) : desc);

        Map<String, Object> created = paymentService.createRecord(org, payload);
        if (bk != null) {
            created.put("eventName", bk.getEvent() != null ? bk.getEvent().getEventName() : "Event");
            created.put("bookingCode", bk.getBookingCode());
        }
        return created;
    }

    @Transactional
    public Map<String, Object> updateOrganizerEventPayment(UserAccount org, Long paymentId, Map<String, Object> body) {
        PlatformPaymentRecord existing = paymentRecordRepository.findById(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment record not found."));
        if (!Objects.equals(existing.getPayer().getId(), org.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not allowed to update this payment record.");
        }
        Map<String, Object> payload = new LinkedHashMap<>(body);
        String reqStatus = strOrDefault(body.get("paymentStatus"), "").toUpperCase(Locale.ROOT);
        String payType = strOrDefault(body.get("paymentType"), "").toUpperCase(Locale.ROOT);
        if (Set.of("PAID", "ADVANCE_PAID", "PARTIALLY_PAID").contains(reqStatus) || Set.of("ADVANCE", "PARTIAL", "FULL").contains(payType)) {
            requireSignedEventContract(org, existing.getReceiver() != null ? existing.getReceiver().getId() : null, existing.getRelatedRecordId());
        }
        BigDecimal totalAmt = existing.getTotalAmount() != null ? existing.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal curPaid = existing.getPaidAmount() != null ? existing.getPaidAmount() : BigDecimal.ZERO;
        if (Boolean.TRUE.equals(body.get("incremental")) && body.get("paidAmount") != null) {
            BigDecimal addAmt = toDecimal(body.get("paidAmount"), BigDecimal.ZERO).max(BigDecimal.ZERO);
            BigDecimal nextPaid = curPaid.add(addAmt);
            BigDecimal gstAllowance = curPaid.compareTo(BigDecimal.ZERO) == 0
                    ? totalAmt.multiply(new BigDecimal("0.18")).setScale(2, java.math.RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            BigDecimal maxTotalWithGst = totalAmt.add(gstAllowance);
            if (totalAmt.compareTo(BigDecimal.ZERO) > 0 && nextPaid.compareTo(maxTotalWithGst) > 0) {
                BigDecimal remAllowed = maxTotalWithGst.subtract(curPaid).max(BigDecimal.ZERO);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Payment amount (₹" + addAmt + ") exceeds the remaining contract balance"
                                + (gstAllowance.compareTo(BigDecimal.ZERO) > 0 ? " with 18% GST" : "")
                                + " (₹" + remAllowed + ").");
            }
            payload.put("paidAmount", nextPaid);
            BigDecimal rem = totalAmt.subtract(nextPaid).max(BigDecimal.ZERO);
            if ("ADVANCE".equals(payType)) {
                payload.put("paymentStatus", "ADVANCE_PAID");
                if (existing.getAdvanceAmount() == null || existing.getAdvanceAmount().compareTo(BigDecimal.ZERO) == 0) {
                    existing.setAdvanceAmount(addAmt);
                    paymentRecordRepository.save(existing);
                }
            } else if (rem.compareTo(BigDecimal.ZERO) == 0 && totalAmt.compareTo(BigDecimal.ZERO) > 0) {
                payload.put("paymentStatus", "PAID");
            } else if (nextPaid.compareTo(BigDecimal.ZERO) > 0) {
                payload.put("paymentStatus", "PARTIALLY_PAID");
            }
        } else if ("PAID".equals(reqStatus) && (!payload.containsKey("paidAmount") || payload.get("paidAmount") == null)) {
            payload.put("paidAmount", existing.getTotalAmount());
        }
        return paymentService.updatePaymentStatus(org, paymentId, payload);
    }

    @Transactional
    public Map<String, Object> deleteOrganizerEventPayment(UserAccount org, Long paymentId) {
        paymentService.deleteRecord(org, paymentId);
        return Map.of("deleted", true, "id", paymentId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listProfessionalEventPayments(UserAccount prof) {
        List<EventProfessionalBooking> myBookings = profBookingRepository.findByProfessionalOrderByIdDesc(prof);
        Map<Long, EventProfessionalBooking> bookingById = new HashMap<>();
        for (EventProfessionalBooking b : myBookings) {
            bookingById.put(b.getId(), b);
        }

        Set<Long> trackedBookingIds = new HashSet<>();
        List<Map<String, Object>> out = new ArrayList<>();

        List<PlatformPaymentRecord> records = paymentRecordRepository.findByParticipantId(prof.getId()).stream()
                .filter(p -> p.getReceiver() != null && Objects.equals(p.getReceiver().getId(), prof.getId()))
                .filter(p -> p.getRelatedModule() != null && p.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("EVENT"))
                .sorted((a, b) -> Long.compare(b.getId(), a.getId()))
                .toList();

        for (PlatformPaymentRecord p : records) {
            if (p.getRelatedRecordId() != null) {
                trackedBookingIds.add(p.getRelatedRecordId());
            }
            EventProfessionalBooking bk = p.getRelatedRecordId() != null ? bookingById.get(p.getRelatedRecordId()) : null;
            out.add(toEventPaymentMap(p, bk));
        }

        for (EventProfessionalBooking b : myBookings) {
            String st = b.getStatus() == null ? "" : b.getStatus().trim().toUpperCase(Locale.ROOT);
            if (!"CONFIRMED".equals(st) && !"COMPLETED".equals(st)) continue;
            if (trackedBookingIds.contains(b.getId())) continue;
            BigDecimal fee = b.getCounterOfferFee() != null ? b.getCounterOfferFee() : b.getOfferedFee();
            if (fee == null || fee.compareTo(BigDecimal.ZERO) <= 0) continue;

            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", "EVT-BK-" + b.getId());
            m.put("bookingId", b.getId());
            m.put("bookingCode", b.getBookingCode());
            m.put("transactionReference", "EVT-" + b.getId());
            m.put("organizerName", b.getOrganizer() != null ? b.getOrganizer().getFullName() : "Event Organizer");
            m.put("eventName", b.getEvent() != null ? b.getEvent().getEventName() : "Event Assignment");
            m.put("title", (b.getEvent() != null ? b.getEvent().getEventName() : "Event") + " — " + (b.getRequiredCategory() != null ? b.getRequiredCategory() : "Appearance"));
            m.put("amountInr", fee);
            m.put("totalAmount", fee);
            m.put("paidAmount", BigDecimal.ZERO);
            m.put("pendingAmount", fee);
            m.put("paymentStatus", "PENDING");
            m.put("paymentMethod", "PENDING");
            LocalDateTime dt = b.getUpdatedAt() != null ? b.getUpdatedAt() : b.getCreatedAt();
            m.put("paymentDate", dt != null ? dt.toLocalDate().toString() : "");
            m.put("paymentDateTime", dt != null ? dt.toString() : "");
            m.put("notes", "Confirmed event booking (" + st + ") — awaiting organizer payment");
            out.add(m);
        }
        return out;
    }

    private Map<String, Object> toEventPaymentMap(PlatformPaymentRecord p, EventProfessionalBooking bk) {
        BigDecimal total = p.getTotalAmount() != null ? p.getTotalAmount() : BigDecimal.ZERO;
        BigDecimal paid = p.getPaidAmount() != null ? p.getPaidAmount() : BigDecimal.ZERO;
        BigDecimal pending = p.getPendingAmount() != null ? p.getPendingAmount() : total.subtract(paid).max(BigDecimal.ZERO);
        LocalDateTime ts = p.getUpdatedAt() != null ? p.getUpdatedAt() : p.getCreatedAt();
        LocalDateTime dt = (p.getPaymentDate() != null && ts != null)
                ? LocalDateTime.of(p.getPaymentDate(), ts.toLocalTime())
                : (ts != null ? ts : (p.getPaymentDate() != null ? p.getPaymentDate().atStartOfDay() : null));

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", p.getId());
        m.put("transactionReference", p.getTransactionReference());
        m.put("relatedModule", p.getRelatedModule());
        m.put("relatedRecordId", p.getRelatedRecordId());
        m.put("bookingId", bk != null ? bk.getId() : p.getRelatedRecordId());
        m.put("bookingCode", bk != null ? bk.getBookingCode() : p.getTransactionReference());
        m.put("eventName", bk != null && bk.getEvent() != null ? bk.getEvent().getEventName() : "Event Engagement");
        m.put("organizerId", p.getPayer() != null ? p.getPayer().getId() : null);
        m.put("organizerName", p.getPayer() != null ? p.getPayer().getFullName() : "Event Organizer");
        m.put("professionalId", p.getReceiver() != null ? p.getReceiver().getId() : null);
        m.put("professionalName", p.getReceiver() != null ? p.getReceiver().getFullName() : "Professional");
        m.put("title", p.getDescription() != null && !p.getDescription().isBlank() ? p.getDescription() : "Event Professional Fee");
        m.put("amountInr", total);
        m.put("totalAmount", total);
        m.put("advanceAmount", p.getAdvanceAmount() != null ? p.getAdvanceAmount() : BigDecimal.ZERO);
        m.put("paidAmount", paid);
        m.put("pendingAmount", pending);
        m.put("paymentStatus", p.getPaymentStatus());
        m.put("paymentMethod", p.getPaymentMethod() != null ? p.getPaymentMethod() : "UPI");
        m.put("paymentDate", p.getPaymentDate() != null ? p.getPaymentDate().toString() : (dt != null ? dt.toLocalDate().toString() : ""));
        m.put("paymentDateTime", dt != null ? dt.toString() : "");
        m.put("notes", p.getDescription() != null ? p.getDescription() : "");
        return m;
    }

    private boolean isContractSigned(PlatformContract c) {
        if (c == null) return false;
        if (c.isAcceptedBySecondParty()) return true;
        String st = c.getContractStatus() == null ? "" : c.getContractStatus().trim().toUpperCase(Locale.ROOT);
        return Set.of("ACCEPTED", "SIGNED", "ACTIVE", "COMPLETED").contains(st);
    }

    private void requireSignedEventContract(UserAccount org, Long professionalId, Long bookingId) {
        boolean signed = contractRepository.findByPartyId(org.getId()).stream()
                .filter(c -> c.getFirstParty() != null && Objects.equals(c.getFirstParty().getId(), org.getId()))
                .filter(c -> c.getRelatedModule() != null && c.getRelatedModule().trim().toUpperCase(Locale.ROOT).startsWith("EVENT"))
                .filter(c -> (bookingId != null && Objects.equals(c.getRelatedRecordId(), bookingId))
                        || (professionalId != null && c.getSecondParty() != null && Objects.equals(c.getSecondParty().getId(), professionalId)))
                .anyMatch(this::isContractSigned);
        if (!signed) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Professional must sign the event contract before payment can be logged or settled.");
        }
    }

    private BigDecimal nonNegative(BigDecimal val, String field) {
        if (val == null || val.compareTo(BigDecimal.ZERO) < 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " cannot be negative.");
        }
        return val;
    }

    private BigDecimal positive(BigDecimal val, String field) {
        if (val == null || val.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, field + " must be greater than zero.");
        }
        return val;
    }

    private boolean timesOverlap(String s1, String e1, String s2, String e2) {
        if (s1 == null || e1 == null || s2 == null || e2 == null || s1.isBlank() || e1.isBlank() || s2.isBlank() || e2.isBlank()) {
            return true;
        }
        return s1.compareTo(e2) < 0 && s2.compareTo(e1) < 0;
    }

    private String nowIso() {
        return LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    private String str(Object o) { return o == null ? null : String.valueOf(o); }
    private String strOrDefault(Object o, String def) {
        String s = str(o);
        return (s == null || s.isBlank()) ? def : s.trim();
    }
    private String trimOrNull(String s) { return (s == null || s.trim().isEmpty()) ? null : s.trim(); }
    private String norm(String s) { return s == null ? "" : s.trim().toLowerCase(); }
    private boolean containsIgnoreCase(String hay, String needle) {
        return hay != null && hay.toLowerCase().contains(needle);
    }
    private Long toLong(Object o) {
        if (o == null) return null;
        try { return Long.parseLong(String.valueOf(o)); } catch (Exception e) { return null; }
    }
    private int toInt(Object o, int def) {
        if (o == null) return def;
        try { return Integer.parseInt(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    private BigDecimal toDecimal(Object o, BigDecimal def) {
        if (o == null) return def;
        try { return new BigDecimal(String.valueOf(o)); } catch (Exception e) { return def; }
    }
    private boolean toBool(Object o, boolean def) {
        if (o == null) return def;
        return Boolean.parseBoolean(String.valueOf(o));
    }
    private LocalDate parseDate(Object o) {
        if (o == null || String.valueOf(o).isBlank()) return null;
        try { return LocalDate.parse(String.valueOf(o).trim()); } catch (Exception e) { return null; }
    }
}
