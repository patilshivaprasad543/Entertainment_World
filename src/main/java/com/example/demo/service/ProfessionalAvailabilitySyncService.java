package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import com.talentplatform.brand.enums.HireRequestStatus;
import com.talentplatform.brand.model.BrandCampaignPitch;
import com.talentplatform.brand.model.BrandProfessionalContract;
import com.talentplatform.brand.model.Campaign;
import com.talentplatform.brand.model.DirectContract;
import com.talentplatform.brand.model.HireRequest;
import com.talentplatform.brand.model.TalentProfile;
import com.talentplatform.brand.repository.*;
import in.sp.main.entity.ActorOffer;
import in.sp.main.entity.ArtistContract;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingProject;
import in.sp.main.entity.ProductionScheduleItem;
import in.sp.main.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Keeps Professional Availability Calendar synchronized across:
 *  - Movie Shoots & Contracts (ProductionScheduleItem, ActorOffer, ArtistContract)
 *  - Event Bookings & Schedules (EventProfessionalBooking, EventScheduleItem)
 *  - Brand Bookings & Contracts (BrandProfessionalContract, DirectContract, BrandCampaign/Participant, HireRequest, BrandCampaignPitch)
 *
 * Also preserves manual "Mark Available" overrides when a booking cancels unexpectedly in real life.
 */
@Service
public class ProfessionalAvailabilitySyncService {

    private static final Pattern ISO_DATE_PATTERN = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})");
    private static final int MAX_RANGE_DAYS = 60;

    private record BookingSlot(String sourceKey, String sourceType, String label) {}

    @Autowired(required = false) private ProfessionalAvailabilityRepository availabilityRepository;
    @Autowired(required = false) private UserAccountRepository userAccountRepository;
    @Autowired(required = false) private ArtistProfileRepository artistRepo;
    @Autowired(required = false) private ActorOfferRepository actorOfferRepo;
    @Autowired(required = false) private ArtistContractRepository artistContractRepo;
    @Autowired(required = false) private CastingProjectRepository castingProjectRepo;
    @Autowired(required = false) private ProductionScheduleItemRepository shootScheduleRepo;
    @Autowired(required = false) private EventProfessionalBookingRepository eventBookingRepo;
    @Autowired(required = false) private EventScheduleItemRepository eventScheduleRepo;
    @Autowired(required = false) private BrandProfessionalContractRepository brandContractRepo;
    @Autowired(required = false) private DirectContractRepository directContractRepo;
    @Autowired(required = false) private CampaignRepository campaignRepo;
    @Autowired(required = false) private CampaignParticipantRepository campaignParticipantRepo;
    @Autowired(required = false) private HireRequestRepository hireRequestRepo;
    @Autowired(required = false) private BrandCampaignPitchRepository brandCampaignPitchRepo;
    @Autowired(required = false) private TalentProfileRepository talentProfileRepo;

    @Transactional
    public void syncForUser(UserAccount user) {
        if (user == null || user.getId() == null || availabilityRepository == null || userAccountRepository == null) {
            return;
        }
        UserRole role = user.getRole();
        if (role != UserRole.ACTOR && role != UserRole.INFLUENCER) {
            return;
        }
        reconcile(user);
    }

    @Transactional
    public void syncForUserId(Long userId) {
        if (userId == null || userAccountRepository == null) return;
        userAccountRepository.findById(userId).ifPresent(this::syncForUser);
    }

    @Transactional
    public void syncForEmail(String email) {
        if (email == null || email.isBlank() || userAccountRepository == null) return;
        String clean = email.trim();
        userAccountRepository.findFirstByEmailIgnoreCase(clean).ifPresent(this::syncForUser);
    }

    @Transactional
    public void syncForArtist(ArtistProfile artist) {
        if (artist != null && artist.getEmail() != null && !artist.getEmail().isBlank()) {
            syncForEmail(artist.getEmail());
        }
    }

    @Transactional
    public void syncForArtistIds(Collection<Long> artistIds) {
        if (artistIds == null || artistIds.isEmpty() || artistRepo == null) return;
        for (ArtistProfile ap : artistRepo.findAllById(artistIds)) {
            syncForArtist(ap);
        }
    }

    @Transactional
    public void syncForTalentId(Long talentId) {
        if (talentId == null || talentProfileRepo == null) return;
        talentProfileRepo.findById(talentId).ifPresent(tp -> syncForEmail(tp.getAccountEmail()));
    }

    public UserAccount resolveUserForTalentId(Long talentId) {
        if (talentId == null || talentProfileRepo == null || userAccountRepository == null) return null;
        return talentProfileRepo.findById(talentId)
                .map(TalentProfile::getAccountEmail)
                .filter(e -> e != null && !e.isBlank())
                .flatMap(email -> userAccountRepository.findFirstByEmailIgnoreCase(email.trim()))
                .filter(u -> u.getRole() == UserRole.ACTOR || u.getRole() == UserRole.INFLUENCER)
                .orElse(null);
    }

    @Transactional
    public List<Map<String, Object>> syncAndListForUser(UserAccount user) {
        syncForUser(user);
        if (user == null || availabilityRepository == null) return List.of();
        Map<LocalDate, List<BookingSlot>> activeByDate = collectActiveBookings(user);
        return availabilityRepository.findByUserOrderByAvailableDateAsc(user).stream()
                .map(a -> toEntryMap(a, activeByDate.getOrDefault(a.getAvailableDate(), List.of())))
                .toList();
    }

    @Transactional
    public List<Map<String, Object>> syncAndListForRange(UserAccount user, LocalDate from, LocalDate to) {
        syncForUser(user);
        if (user == null || availabilityRepository == null) return List.of();
        Map<LocalDate, List<BookingSlot>> activeByDate = collectActiveBookings(user);
        return availabilityRepository.findByUserOrderByAvailableDateAsc(user).stream()
                .filter(a -> a.getAvailableDate() != null
                        && (from == null || !a.getAvailableDate().isBefore(from))
                        && (to == null || !a.getAvailableDate().isAfter(to)))
                .map(a -> toEntryMap(a, activeByDate.getOrDefault(a.getAvailableDate(), List.of())))
                .toList();
    }

    @Transactional
    public Map<String, Object> markManualAvailability(UserAccount me, LocalDate date, String rawStatus, String rawNote) {
        syncForUser(me);
        String status = rawStatus == null || rawStatus.isBlank()
                ? "AVAILABLE" : rawStatus.trim().toUpperCase(Locale.ROOT);
        if ("BOOKED".equals(status)) {
            status = "BLOCKED";
        }

        Map<LocalDate, List<BookingSlot>> activeByDate = collectActiveBookings(me);
        List<BookingSlot> activeOnDate = activeByDate.getOrDefault(date, List.of());

        ProfessionalAvailability item = availabilityRepository.findByUserAndAvailableDate(me, date)
                .orElseGet(ProfessionalAvailability::new);
        item.setUser(me);
        item.setAvailableDate(date);
        item.setStatus(status);

        String trimmedNote = rawNote == null ? "" : rawNote.trim();
        if ("AVAILABLE".equals(status)) {
            if (!activeOnDate.isEmpty()) {
                item.setManualOverride(true);
                item.setSourceKey(joinSourceKeys(activeOnDate));
                item.setBookingSource(null);
                item.setNote(trimmedNote.isEmpty() ? "Available (Updated after schedule change / cancellation)" : truncate(trimmedNote, 240));
            } else {
                item.setManualOverride(false);
                item.setSourceKey(null);
                item.setBookingSource(null);
                item.setNote(trimmedNote.isEmpty() ? "Available for bookings" : truncate(trimmedNote, 240));
            }
        } else {
            item.setManualOverride(false);
            String cleanedBlockedNote = trimmedNote.toLowerCase(Locale.ROOT).startsWith("available") ? "" : trimmedNote;
            if (!activeOnDate.isEmpty() && cleanedBlockedNote.isEmpty()) {
                item.setBookingSource(activeOnDate.get(0).sourceType());
                item.setSourceKey(joinSourceKeys(activeOnDate));
                item.setNote(truncate(joinLabels(activeOnDate), 240));
            } else {
                item.setBookingSource(!activeOnDate.isEmpty() ? activeOnDate.get(0).sourceType() : null);
                item.setSourceKey(!activeOnDate.isEmpty() ? joinSourceKeys(activeOnDate) : null);
                item.setNote(cleanedBlockedNote.isEmpty() ? "Busy" : truncate(cleanedBlockedNote, 240));
            }
        }

        ProfessionalAvailability saved = availabilityRepository.save(item);
        refreshAvailabilityLabel(me);
        return toEntryMap(saved);
    }

    /**
     * Suppresses ONE specific booking sourceKey on a date while leaving any other
     * programs scheduled on that same date completely untouched.
     */
    @Transactional
    public void suppressSingleSourceOnDate(UserAccount me, LocalDate date, String sourceKey, String reason) {
        if (me == null || date == null || !nonBlank(sourceKey) || availabilityRepository == null) return;
        ProfessionalAvailability row = availabilityRepository.findByUserAndAvailableDate(me, date)
                .orElseGet(() -> {
                    ProfessionalAvailability pa = new ProfessionalAvailability();
                    pa.setUser(me);
                    pa.setAvailableDate(date);
                    pa.setStatus("BLOCKED");
                    return pa;
                });
        Set<String> suppressed = parseKeySet(row.getSuppressedSourceKeys());
        suppressed.add(sourceKey.trim());
        row.setSuppressedSourceKeys(truncate(String.join("|", suppressed), 390));
        availabilityRepository.save(row);
        reconcile(me);
    }

    /**
     * Appends a single rescheduled/personal booking note on a target date without
     * overwriting any other programs already scheduled on that date.
     */
    @Transactional
    public void addExtraBookingNoteOnDate(UserAccount me, LocalDate date, String label) {
        if (me == null || date == null || !nonBlank(label) || availabilityRepository == null) return;
        String cleanLabel = truncate(label.trim(), 220);
        ProfessionalAvailability row = availabilityRepository.findByUserAndAvailableDate(me, date)
                .orElseGet(() -> {
                    ProfessionalAvailability pa = new ProfessionalAvailability();
                    pa.setUser(me);
                    pa.setAvailableDate(date);
                    pa.setStatus("BLOCKED");
                    pa.setNote(cleanLabel);
                    return pa;
                });
        List<String> extras = new ArrayList<>();
        if (nonBlank(row.getExtraNote())) {
            for (String part : row.getExtraNote().split("\\s*•\\s*")) {
                String t = part.trim();
                if (!t.isEmpty() && !t.equalsIgnoreCase(cleanLabel)) extras.add(t);
            }
        }
        extras.add(cleanLabel);
        row.setExtraNote(truncate(String.join(" • ", extras), 490));
        row.setStatus("BLOCKED");
        row.setManualOverride(false);
        availabilityRepository.save(row);
        reconcile(me);
    }

    @Transactional
    public void deleteOrClearAvailability(UserAccount me, LocalDate date) {
        if (me == null || date == null || availabilityRepository == null) return;
        Map<LocalDate, List<BookingSlot>> activeByDate = collectActiveBookings(me);
        List<BookingSlot> activeOnDate = activeByDate.getOrDefault(date, List.of());
        Optional<ProfessionalAvailability> existing = availabilityRepository.findByUserAndAvailableDate(me, date);
        if (!activeOnDate.isEmpty()) {
            // Deleting/releasing a date that has an active booking in DB marks it AVAILABLE via override
            markManualAvailability(me, date, "AVAILABLE", "Available (Updated by professional)");
            return;
        }
        existing.ifPresent(availabilityRepository::delete);
        refreshAvailabilityLabel(me);
    }

    @Transactional
    public Map<String, Object> checkAvailabilityOnDate(UserAccount prof, LocalDate targetDate) {
        syncForUser(prof);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("professionalId", prof.getId());
        out.put("professionalName", prof.getFullName());
        out.put("date", targetDate.toString());

        Optional<ProfessionalAvailability> opt = availabilityRepository != null
                ? availabilityRepository.findByUserAndAvailableDate(prof, targetDate)
                : Optional.empty();
        if (opt.isPresent()) {
            ProfessionalAvailability pa = opt.get();
            String st = pa.getStatus() == null ? "AVAILABLE" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
            if ("AVAILABLE".equals(st)) {
                String note = pa.getNote() == null ? "" : pa.getNote().trim();
                out.put("available", true);
                out.put("status", "AVAILABLE");
                out.put("bookingSource", "");
                out.put("note", note);
                out.put("manualOverride", pa.isManualOverride());
                out.put("movieShootBooked", false);
                out.put("promotionAvailable", true);
                out.put("reason", prof.getFullName() + " is available on " + targetDate + (note.isEmpty() ? "." : " (" + note + ")."));
                return out;
            }
            boolean isBooked = isBookingManaged(pa);
            boolean movieShootBooked = isBooked && "MOVIE".equalsIgnoreCase(pa.getBookingSource());
            String note = pa.getNote() == null ? "" : pa.getNote().trim();
            String notePart = note.isEmpty() ? "" : " (" + note + ")";
            out.put("available", false);
            out.put("status", isBooked ? "BOOKED" : st);
            out.put("calendarStatus", st);
            out.put("booked", isBooked);
            out.put("bookingSource", pa.getBookingSource() == null ? "" : pa.getBookingSource());
            out.put("note", note);
            out.put("manualOverride", pa.isManualOverride());
            out.put("movieShootBooked", movieShootBooked);
            out.put("promotionAvailable", movieShootBooked);
            out.put("reason", prof.getFullName() + " is not available on " + targetDate + (isBooked ? " — booked" : " — marked " + st) + notePart
                    + (movieShootBooked ? " (Promotions available on this date)." : "."));
            return out;
        }

        out.put("available", true);
        out.put("status", "AVAILABLE");
        out.put("bookingSource", "");
        out.put("note", "");
        out.put("manualOverride", false);
        out.put("movieShootBooked", false);
        out.put("promotionAvailable", true);
        out.put("reason", prof.getFullName() + " is available on " + targetDate + ".");
        return out;
    }

    @Transactional
    public Map<String, Object> checkAvailabilityForPurpose(UserAccount prof, LocalDate targetDate, String purpose) {
        Map<String, Object> check = checkAvailabilityOnDate(prof, targetDate);
        String p = purpose == null ? "" : purpose.trim().toUpperCase(Locale.ROOT);
        boolean isPromotion = "PROMOTION".equals(p) || "PROMOTIONS".equals(p) || "BRAND".equals(p);
        if (isPromotion && Boolean.TRUE.equals(check.get("promotionAvailable")) && !Boolean.TRUE.equals(check.get("available"))) {
            Map<String, Object> out = new LinkedHashMap<>(check);
            out.put("available", true);
            out.put("status", "AVAILABLE");
            out.put("purpose", "PROMOTION");
            out.put("reason", prof.getFullName() + " has a Movie Shoot on " + targetDate + ", so promotions are available on this date.");
            return out;
        }
        return check;
    }

    @Transactional
    public Map<String, Object> checkConflictExcludingSource(UserAccount prof, LocalDate targetDate, String excludeSourceKey) {
        Map<String, Object> check = checkAvailabilityOnDate(prof, targetDate);
        if (!Boolean.TRUE.equals(check.get("available")) && nonBlank(excludeSourceKey) && availabilityRepository != null) {
            Optional<ProfessionalAvailability> opt = availabilityRepository.findByUserAndAvailableDate(prof, targetDate);
            if (opt.isPresent()) {
                String sk = opt.get().getSourceKey();
                if (excludeSourceKey.equals(sk)) {
                    Map<String, Object> ok = new LinkedHashMap<>(check);
                    ok.put("available", true);
                    ok.put("status", "AVAILABLE");
                    ok.put("reason", prof.getFullName() + " is available for this booking update on " + targetDate + ".");
                    return ok;
                }
            }
        }
        return check;
    }

    public Map<String, Object> toEntryMap(ProfessionalAvailability a) {
        return toEntryMap(a, List.of());
    }

    public Map<String, Object> toEntryMap(ProfessionalAvailability a, List<BookingSlot> activeOnDate) {
        String rawSt = a.getStatus() == null ? "AVAILABLE" : a.getStatus().trim().toUpperCase(Locale.ROOT);
        boolean isAvail = "AVAILABLE".equals(rawSt);
        boolean booked = !isAvail && isBookingManaged(a);
        boolean movieShootBooked = booked && "MOVIE".equalsIgnoreCase(a.getBookingSource());
        boolean promotionAvailable = isAvail || movieShootBooked;
        Set<String> suppressed = parseKeySet(a.getSuppressedSourceKeys());
        List<Map<String, Object>> sourceItems = new ArrayList<>();
        if (activeOnDate != null) {
            for (BookingSlot slot : activeOnDate) {
                if (suppressed.contains(slot.sourceKey())) continue;
                Map<String, Object> item = new LinkedHashMap<>();
                item.put("sourceKey", slot.sourceKey());
                item.put("sourceType", slot.sourceType());
                item.put("label", slot.label());
                sourceItems.add(item);
            }
        }
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("date", a.getAvailableDate().toString());
        m.put("status", isAvail ? "AVAILABLE" : "BLOCKED");
        m.put("effectiveStatus", isAvail ? "AVAILABLE" : (booked ? "BOOKED" : "BLOCKED"));
        m.put("booked", booked);
        m.put("bookingSource", a.getBookingSource() == null ? "" : a.getBookingSource());
        m.put("sourceKey", a.getSourceKey() == null ? "" : a.getSourceKey());
        m.put("sourceItems", sourceItems);
        m.put("extraNote", a.getExtraNote() == null ? "" : a.getExtraNote());
        m.put("movieShootBooked", movieShootBooked);
        m.put("promotionAvailable", promotionAvailable);
        m.put("manualOverride", a.isManualOverride());
        m.put("note", a.getNote() == null ? "" : a.getNote());
        return m;
    }

    public String computeAvailabilityLabel(List<ProfessionalAvailability> dates) {
        LocalDate today = LocalDate.now();
        List<LocalDate> avail = dates.stream()
                .filter(d -> d.getAvailableDate() != null && !d.getAvailableDate().isBefore(today))
                .filter(d -> "AVAILABLE".equalsIgnoreCase(d.getStatus()))
                .map(ProfessionalAvailability::getAvailableDate)
                .sorted()
                .toList();
        List<LocalDate> blocked = dates.stream()
                .filter(d -> d.getAvailableDate() != null && !d.getAvailableDate().isBefore(today))
                .filter(d -> !"AVAILABLE".equalsIgnoreCase(d.getStatus()))
                .map(ProfessionalAvailability::getAvailableDate)
                .sorted()
                .toList();
        boolean todayBlocked = blocked.stream().anyMatch(d -> d.equals(today));
        if (!avail.isEmpty()) {
            LocalDate nextAvail = avail.get(0);
            String plural = avail.size() == 1 ? "" : "s";
            if (!todayBlocked && !nextAvail.isAfter(today.plusDays(7))) {
                return "Available immediately (" + avail.size() + " open date" + plural + ")";
            }
            return "Available from " + nextAvail + " (" + avail.size() + " open date" + plural + ")";
        }
        if (!blocked.isEmpty()) {
            String plural = blocked.size() == 1 ? "" : "s";
            return "Currently booked (" + blocked.size() + " blocked date" + plural + ")";
        }
        return "No dates marked in calendar";
    }

    // ==================== RECONCILIATION ENGINE ====================

    private void reconcile(UserAccount prof) {
        Map<LocalDate, List<BookingSlot>> activeByDate = collectActiveBookings(prof);
        List<ProfessionalAvailability> existingRows = availabilityRepository.findByUserOrderByAvailableDateAsc(prof);
        Map<LocalDate, ProfessionalAvailability> rowByDate = new LinkedHashMap<>();
        for (ProfessionalAvailability av : existingRows) {
            if (av.getAvailableDate() != null) {
                rowByDate.put(av.getAvailableDate(), av);
            }
        }

        Set<LocalDate> allDates = new TreeSet<>(rowByDate.keySet());
        allDates.addAll(activeByDate.keySet());
        boolean changed = false;

        for (LocalDate d : allDates) {
            List<BookingSlot> rawActive = activeByDate.getOrDefault(d, List.of());
            ProfessionalAvailability row = rowByDate.get(d);
            Set<String> suppressed = row != null ? parseKeySet(row.getSuppressedSourceKeys()) : Set.of();
            List<BookingSlot> active = suppressed.isEmpty() ? rawActive
                    : rawActive.stream().filter(s -> !suppressed.contains(s.sourceKey())).toList();
            String extraNote = row != null && nonBlank(row.getExtraNote()) ? row.getExtraNote().trim() : "";

            if (!active.isEmpty()) {
                String desiredKeys = joinSourceKeys(active);
                String desiredType = active.get(0).sourceType();
                String combinedLabels = joinLabels(active);
                if (!extraNote.isEmpty()) {
                    combinedLabels = combinedLabels.isEmpty() ? extraNote : combinedLabels + " • " + extraNote;
                }
                String desiredNote = truncate(combinedLabels, 240);

                if (row == null) {
                    ProfessionalAvailability created = new ProfessionalAvailability();
                    created.setUser(prof);
                    created.setAvailableDate(d);
                    created.setStatus("BLOCKED");
                    created.setBookingSource(desiredType);
                    created.setSourceKey(desiredKeys);
                    created.setNote(desiredNote);
                    created.setManualOverride(false);
                    availabilityRepository.save(created);
                    changed = true;
                } else if (row.isManualOverride() && "AVAILABLE".equalsIgnoreCase(row.getStatus())
                        && allActiveKeysSuppressed(row.getSourceKey(), active)) {
                    // Preserve explicit professional "Available" override for already-suppressed bookings
                    continue;
                } else {
                    boolean rowChanged = !"BLOCKED".equalsIgnoreCase(row.getStatus())
                            || !Objects.equals(row.getBookingSource(), desiredType)
                            || !Objects.equals(row.getSourceKey(), desiredKeys)
                            || !Objects.equals(row.getNote(), desiredNote)
                            || row.isManualOverride();
                    if (rowChanged) {
                        row.setStatus("BLOCKED");
                        row.setBookingSource(desiredType);
                        row.setSourceKey(desiredKeys);
                        row.setNote(desiredNote);
                        row.setManualOverride(false);
                        availabilityRepository.save(row);
                        changed = true;
                    }
                }
            } else if (row != null && !extraNote.isEmpty()) {
                String desiredNote = truncate(extraNote, 240);
                boolean rowChanged = !"BLOCKED".equalsIgnoreCase(row.getStatus())
                        || row.getSourceKey() != null
                        || row.getBookingSource() != null
                        || !Objects.equals(row.getNote(), desiredNote)
                        || row.isManualOverride();
                if (rowChanged) {
                    row.setStatus("BLOCKED");
                    row.setBookingSource(null);
                    row.setSourceKey(null);
                    row.setNote(desiredNote);
                    row.setManualOverride(false);
                    availabilityRepository.save(row);
                    changed = true;
                }
            } else if (row != null) {
                boolean wasBookingRow = nonBlank(row.getSourceKey()) || nonBlank(row.getBookingSource());
                if (wasBookingRow) {
                    if ("AVAILABLE".equalsIgnoreCase(row.getStatus()) && row.isManualOverride()) {
                        row.setSourceKey(null);
                        row.setBookingSource(null);
                        row.setManualOverride(false);
                        availabilityRepository.save(row);
                    } else if (!"AVAILABLE".equalsIgnoreCase(row.getStatus())) {
                        // Underlying booking was cancelled/deleted (or single-cancelled) -> free date automatically
                        availabilityRepository.delete(row);
                    }
                    changed = true;
                }
            }
        }

        if (changed || prof.getAvailabilityLabel() == null || prof.getAvailabilityLabel().isBlank()) {
            refreshAvailabilityLabel(prof);
        }
    }

    private void refreshAvailabilityLabel(UserAccount prof) {
        if (availabilityRepository == null || userAccountRepository == null || prof == null) return;
        List<ProfessionalAvailability> dates = availabilityRepository.findByUserOrderByAvailableDateAsc(prof);
        String nextLabel = computeAvailabilityLabel(dates);
        if (!Objects.equals(nextLabel, prof.getAvailabilityLabel())) {
            prof.setAvailabilityLabel(nextLabel);
            userAccountRepository.save(prof);
        }
    }

    private Map<LocalDate, List<BookingSlot>> collectActiveBookings(UserAccount prof) {
        Map<LocalDate, List<BookingSlot>> out = new LinkedHashMap<>();
        collectMovieBookings(prof, out);
        collectEventBookings(prof, out);
        collectBrandBookings(prof, out);
        return out;
    }

    private void collectMovieBookings(UserAccount prof, Map<LocalDate, List<BookingSlot>> out) {
        if (artistRepo == null || prof.getEmail() == null || prof.getEmail().isBlank()) return;
        List<ArtistProfile> artists = artistRepo.findAllByEmailIgnoreCaseOrderByIdDesc(prof.getEmail().trim());
        if (artists.isEmpty()) return;
        List<Long> artistIds = artists.stream().map(ArtistProfile::getId).toList();

        Map<Long, CastingProject> projMap = new HashMap<>();
        if (castingProjectRepo != null) {
            castingProjectRepo.findAll().forEach(p -> projMap.put(p.getId(), p));
        }

        // 1. Confirmed Call Sheets / Production Schedules
        if (shootScheduleRepo != null) {
            for (ProductionScheduleItem s : shootScheduleRepo.findByAssignedArtistIds(artistIds)) {
                if (s.getScheduleDate() == null) continue;
                String st = s.getStatus() == null ? "SCHEDULED" : s.getStatus().trim().toUpperCase(Locale.ROOT);
                if (Set.of("CANCELLED", "CANCELED", "DELETED").contains(st)) continue;
                String projTitle = s.getProject() != null && nonBlank(s.getProject().getProjectTitle())
                        ? s.getProject().getProjectTitle() : "Movie Shoot";
                String scene = nonBlank(s.getSceneTitle()) ? " — " + s.getSceneTitle() : "";
                addSlot(out, s.getScheduleDate(), new BookingSlot("SHOOT:" + s.getId(), "MOVIE",
                        "Booked (Movie Shoot): " + projTitle + scene));
            }
        }

        // 2. Accepted Offers & Signed/Active Movie Contracts
        Map<Long, ArtistContract> contractByOfferId = new LinkedHashMap<>();
        List<ArtistContract> contracts = artistContractRepo != null
                ? artistContractRepo.findByArtistIdInOrderByIdDesc(artistIds) : List.of();
        for (ArtistContract c : contracts) {
            if (c.getOfferId() != null) contractByOfferId.putIfAbsent(c.getOfferId(), c);
        }

        Set<Long> handledContractIds = new HashSet<>();
        if (actorOfferRepo != null) {
            for (Long aid : artistIds) {
                for (ActorOffer o : actorOfferRepo.findByArtistIdOrderByIdDesc(aid)) {
                    ArtistContract linked = contractByOfferId.get(o.getId());
                    if (linked != null) handledContractIds.add(linked.getId());
                    String offerSt = upper(o.getStatus());
                    String contractSt = linked != null ? upper(linked.getContractStatus()) : "";
                    if (Set.of("CANCELLED", "CANCELED", "TERMINATED", "REJECTED", "DECLINED").contains(contractSt)) {
                        continue;
                    }
                    boolean offerActive = Set.of("OFFER_ACCEPTED", "CONFIRMED", "CONTRACT_SIGNED").contains(offerSt);
                    boolean contractActive = Set.of("SIGNED", "ACTIVE", "CONFIRMED").contains(contractSt);
                    if (!offerActive && !contractActive) continue;

                    CastingProject proj = projMap.get(o.getProjectId());
                    String projTitle = proj != null && nonBlank(proj.getProjectTitle()) ? proj.getProjectTitle() : "Movie Shoot";
                    String role = nonBlank(o.getRoleName()) ? " (" + o.getRoleName() + ")" : "";
                    BookingSlot slot = new BookingSlot("MOVIE_OFFER:" + o.getId(), "MOVIE",
                            "Booked (Movie Shoot): " + projTitle + role);
                    for (LocalDate d : resolveCastingDates(o, linked, proj)) {
                        addSlot(out, d, slot);
                    }
                }
            }
        }

        for (ArtistContract c : contracts) {
            if (handledContractIds.contains(c.getId())) continue;
            String st = upper(c.getContractStatus());
            if (!Set.of("SIGNED", "ACTIVE", "CONFIRMED").contains(st)) continue;
            CastingProject proj = projMap.get(c.getProjectId());
            String projTitle = proj != null && nonBlank(proj.getProjectTitle()) ? proj.getProjectTitle() : "Movie Shoot";
            String role = nonBlank(c.getRoleName()) ? " (" + c.getRoleName() + ")" : "";
            BookingSlot slot = new BookingSlot("MOVIE_CONTRACT:" + c.getId(), "MOVIE",
                    "Booked (Movie Shoot): " + projTitle + role);
            for (LocalDate d : resolveCastingDates(null, c, proj)) {
                addSlot(out, d, slot);
            }
        }
    }

    private void collectEventBookings(UserAccount prof, Map<LocalDate, List<BookingSlot>> out) {
        if (eventBookingRepo != null) {
            for (EventProfessionalBooking b : eventBookingRepo.findByProfessionalOrderByIdDesc(prof)) {
                String st = upper(b.getStatus());
                if (!Set.of("ACCEPTED", "CONFIRMED").contains(st)) continue;
                Event ev = b.getEvent();
                if (ev != null && "CANCELLED".equalsIgnoreCase(ev.getStatus())) continue;
                LocalDate d = b.getEventDate() != null ? b.getEventDate() : (ev != null ? ev.getEventDate() : null);
                if (d == null) continue;
                String evName = ev != null && nonBlank(ev.getEventName()) ? ev.getEventName() : "Live Event";
                String role = nonBlank(b.getRequiredCategory()) ? " (" + b.getRequiredCategory() + ")" : "";
                addSlot(out, d, new BookingSlot("EVENT_BK:" + b.getId(), "EVENT",
                        "Booked (Event): " + evName + role));
            }
        }
        if (eventScheduleRepo != null) {
            for (EventScheduleItem s : eventScheduleRepo.findByAssignedProfessionalIdOrderByScheduleDateAscStartTimeAsc(prof.getId())) {
                if (s.getScheduleDate() == null) continue;
                String st = upper(s.getStatus());
                if (Set.of("CANCELLED", "CANCELED", "REJECTED", "DECLINED").contains(st)) continue;
                Event ev = s.getEvent();
                if (ev != null && "CANCELLED".equalsIgnoreCase(ev.getStatus())) continue;
                String evName = ev != null && nonBlank(ev.getEventName()) ? ev.getEventName() : "Event";
                addSlot(out, s.getScheduleDate(), new BookingSlot("EVENT_SCH:" + s.getId(), "EVENT",
                        "Booked (Event): " + evName + (nonBlank(s.getTitle()) ? " — " + s.getTitle() : "")));
            }
        }
    }

    private void collectBrandBookings(UserAccount prof, Map<LocalDate, List<BookingSlot>> out) {
        // 1. Signed / Active Brand-Professional Contracts
        if (brandContractRepo != null) {
            Map<Long, BrandProfessionalContract> contracts = new LinkedHashMap<>();
            brandContractRepo.findByProfessionalUserIdOrderByUpdatedAtDesc(prof.getId())
                    .forEach(c -> contracts.put(c.getId(), c));
            if (nonBlank(prof.getEmail())) {
                brandContractRepo.findByProfessionalEmailIgnoreCaseOrderByUpdatedAtDesc(prof.getEmail().trim())
                        .forEach(c -> contracts.put(c.getId(), c));
            }
            for (BrandProfessionalContract c : contracts.values()) {
                String st = upper(c.getStatus());
                if (!Set.of("PROFESSIONAL_SIGNED", "ACTIVE").contains(st)) continue;
                if ("NDA".equalsIgnoreCase(c.getTemplateType())) continue;

                List<LocalDate> dates = parseIsoList(c.getEventDates());
                if (dates.isEmpty() && c.getStartDate() != null) {
                    LocalDate end = c.getEndDate() != null && !c.getEndDate().isBefore(c.getStartDate()) ? c.getEndDate() : c.getStartDate();
                    long span = ChronoUnit.DAYS.between(c.getStartDate(), end);
                    if (span <= 45) {
                        dates = expandDateRange(c.getStartDate(), end, 45);
                    }
                }
                String label = "Booked (Brand Contract): " + firstNonBlank(c.getBrandName(), "Brand")
                        + (nonBlank(c.getTitle()) ? " — " + c.getTitle() : "");
                BookingSlot slot = new BookingSlot("BRAND_CT:" + c.getId(), "BRAND", label);
                dates.forEach(d -> addSlot(out, d, slot));
            }
        }

        // 2. Direct Hire Contracts
        if (directContractRepo != null && campaignRepo != null) {
            for (DirectContract dc : directContractRepo.findByProfessionalIdOrderByIdDesc(prof.getId())) {
                String st = dc.getContractStatus() != null ? upper(dc.getContractStatus().name()) : "";
                if (!Set.of("SIGNED_BY_PROFESSIONAL", "LOCKED_IN_ESCROW", "ESCROW_LOCKED", "ACTIVE", "IN_PROGRESS").contains(st)) continue;
                Campaign camp = dc.getCampaignId() != null ? campaignRepo.findById(dc.getCampaignId()).orElse(null) : null;
                if (camp == null || "CANCELLED".equalsIgnoreCase(camp.getStatus())) continue;
                List<LocalDate> dates = parseCampaignDates(camp);
                String label = "Booked (Brand Campaign): " + firstNonBlank(camp.getTitle(), "Brand Direct Hire");
                BookingSlot slot = new BookingSlot("BRAND_DH:" + dc.getId(), "BRAND", label);
                dates.forEach(d -> addSlot(out, d, slot));
            }
        }

        // 3. BrandCampaign Participants
        if (campaignParticipantRepo != null) {
            for (CampaignParticipant cp : campaignParticipantRepo.findByProfessionalOrderByIdDesc(prof)) {
                if (!"ACTIVE".equalsIgnoreCase(cp.getStatus())) continue;
                BrandCampaign camp = cp.getCampaign();
                if (camp == null || Set.of("CANCELLED", "COMPLETED").contains(upper(camp.getStatus()))) continue;
                List<LocalDate> dates = expandDateRange(camp.getStartDate(), camp.getEndDate(), MAX_RANGE_DAYS);
                String label = "Booked (Brand Campaign): " + firstNonBlank(camp.getTitle(), "Brand Campaign");
                BookingSlot slot = new BookingSlot("BRAND_CP:" + cp.getId(), "BRAND", label);
                dates.forEach(d -> addSlot(out, d, slot));
            }
        }

        // 4. Accepted Brand Hire Requests (mapped via TalentProfile email)
        if (hireRequestRepo != null && talentProfileRepo != null && campaignRepo != null && nonBlank(prof.getEmail())) {
            talentProfileRepo.findByAccountEmailIgnoreCase(prof.getEmail().trim()).ifPresent(tp -> {
                for (HireRequest hr : hireRequestRepo.findByTalentIdOrderBySentAtDesc(tp.getId())) {
                    if (hr.getStatus() != HireRequestStatus.ACCEPTED && hr.getStatus() != HireRequestStatus.HIRED_IN_ESCROW) {
                        continue;
                    }
                    Campaign camp = hr.getCampaignId() != null ? campaignRepo.findById(hr.getCampaignId()).orElse(null) : null;
                    if (camp == null || "CANCELLED".equalsIgnoreCase(camp.getStatus())) continue;
                    List<LocalDate> dates = parseCampaignDates(camp);
                    String label = "Booked (Brand Shoot): " + firstNonBlank(hr.getCampaignTitle(), camp.getTitle(), "Brand Collaboration");
                    BookingSlot slot = new BookingSlot("BRAND_HR:" + hr.getId(), "BRAND", label);
                    dates.forEach(d -> addSlot(out, d, slot));
                }
            });
        }

        // 5. Hired Campaign Pitches
        if (brandCampaignPitchRepo != null && campaignRepo != null) {
            for (BrandCampaignPitch pitch : brandCampaignPitchRepo.findByApplicantUserIdOrderByCreatedAtDesc(prof.getId())) {
                String st = upper(pitch.getStatus());
                if (!Set.of("HIRED", "ACCEPTED").contains(st)) continue;
                Campaign camp = pitch.getCampaignId() != null ? campaignRepo.findById(pitch.getCampaignId()).orElse(null) : null;
                if (camp == null || "CANCELLED".equalsIgnoreCase(camp.getStatus())) continue;
                List<LocalDate> dates = parseCampaignDates(camp);
                String label = "Booked (Brand Shoot): " + firstNonBlank(pitch.getCampaignTitle(), camp.getTitle(), "Brand Campaign");
                BookingSlot slot = new BookingSlot("BRAND_PITCH:" + pitch.getId(), "BRAND", label);
                dates.forEach(d -> addSlot(out, d, slot));
            }
        }
    }

    // ==================== HELPER METHODS ====================

    private static boolean isBookingManaged(ProfessionalAvailability a) {
        return nonBlank(a.getBookingSource()) || nonBlank(a.getSourceKey())
                || (a.getNote() != null && a.getNote().startsWith("Booked"));
    }

    private static Set<String> parseKeySet(String rawKeys) {
        Set<String> out = new LinkedHashSet<>();
        if (!nonBlank(rawKeys)) return out;
        for (String t : rawKeys.split("\\|")) {
            String trimmed = t.trim();
            if (!trimmed.isEmpty()) out.add(trimmed);
        }
        return out;
    }

    private static boolean allActiveKeysSuppressed(String recordedKeys, List<BookingSlot> active) {
        if (!nonBlank(recordedKeys)) return false;
        Set<String> suppressed = Arrays.stream(recordedKeys.split("\\|"))
                .map(String::trim).filter(s -> !s.isEmpty()).collect(Collectors.toSet());
        for (BookingSlot slot : active) {
            if (!suppressed.contains(slot.sourceKey())) {
                return false;
            }
        }
        return true;
    }

    private static void addSlot(Map<LocalDate, List<BookingSlot>> out, LocalDate date, BookingSlot slot) {
        if (date == null) return;
        out.computeIfAbsent(date, k -> new ArrayList<>()).add(slot);
    }

    private static String joinSourceKeys(List<BookingSlot> slots) {
        String joined = slots.stream().map(BookingSlot::sourceKey).distinct().sorted().collect(Collectors.joining("|"));
        return truncate(joined, 195);
    }

    private static String joinLabels(List<BookingSlot> slots) {
        return slots.stream().map(BookingSlot::label).distinct().collect(Collectors.joining(" • "));
    }

    private static List<LocalDate> parseCampaignDates(Campaign camp) {
        if (camp == null) return List.of();
        LocalDate start = tryParseDate(camp.getStartDate());
        LocalDate end = tryParseDate(camp.getEndDate());
        if (start == null && end != null) start = end;
        return expandDateRange(start, end, MAX_RANGE_DAYS);
    }

    private static List<LocalDate> resolveCastingDates(ActorOffer offer, ArtistContract contract, CastingProject project) {
        String rawSelected = offer != null && nonBlank(offer.getSelectedShootingDates())
                ? offer.getSelectedShootingDates()
                : (contract != null ? contract.getSelectedShootingDates() : null);
        List<LocalDate> selected = parseIsoList(rawSelected);
        if (!selected.isEmpty()) return selected;

        String rawTextDates = offer != null && nonBlank(offer.getShootingDates())
                ? offer.getShootingDates()
                : (contract != null ? contract.getShootingDates() : null);
        LocalDate start = offer != null ? offer.getShootingStartDate() : null;
        LocalDate end = offer != null ? offer.getShootingEndDate() : null;
        if (start == null && nonBlank(rawTextDates)) {
            List<LocalDate> tokens = parseIsoList(rawTextDates);
            if (tokens.size() >= 2 && !rawTextDates.toLowerCase(Locale.ROOT).contains(" to ")) {
                return tokens;
            } else if (!tokens.isEmpty()) {
                start = tokens.get(0);
                end = tokens.get(tokens.size() - 1);
            }
        }
        if (start == null && contract != null) {
            start = contract.getStartDate();
            end = contract.getEndDate();
        }
        if (start == null && project != null) {
            start = project.getShootingStartDate();
            end = project.getShootingEndDate();
        }
        return expandDateRange(start, end, MAX_RANGE_DAYS);
    }

    private static List<LocalDate> expandDateRange(LocalDate start, LocalDate end, int maxDays) {
        if (start == null) return List.of();
        LocalDate effEnd = (end == null || end.isBefore(start)) ? start : end;
        List<LocalDate> list = new ArrayList<>();
        LocalDate cursor = start;
        int guard = 0;
        while (!cursor.isAfter(effEnd) && guard < maxDays) {
            list.add(cursor);
            cursor = cursor.plusDays(1);
            guard++;
        }
        return list;
    }

    private static List<LocalDate> parseIsoList(String raw) {
        if (!nonBlank(raw)) return List.of();
        List<LocalDate> list = new ArrayList<>();
        Matcher m = ISO_DATE_PATTERN.matcher(raw);
        while (m.find()) {
            try { list.add(LocalDate.parse(m.group(1))); } catch (Exception ignored) {}
        }
        return list.stream().distinct().sorted().toList();
    }

    private static LocalDate tryParseDate(String raw) {
        if (!nonBlank(raw)) return null;
        try {
            return LocalDate.parse(raw.trim().substring(0, Math.min(10, raw.trim().length())));
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String upper(String s) {
        return s == null ? "" : s.trim().toUpperCase(Locale.ROOT);
    }

    private static boolean nonBlank(String s) {
        return s != null && !s.isBlank();
    }

    private static String firstNonBlank(String... vals) {
        for (String v : vals) {
            if (nonBlank(v)) return v.trim();
        }
        return "";
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.trim();
        return t.length() > max ? t.substring(0, max) : t;
    }
}
