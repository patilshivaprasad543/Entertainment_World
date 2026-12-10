package com.example.demo.service;

import com.example.demo.model.*;
import com.example.demo.repository.*;
import in.sp.main.entity.ArtistProfile;
import in.sp.main.entity.CastingCompany;
import in.sp.main.entity.CastingProject;
import in.sp.main.repository.ArtistProfileRepository;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.repository.CastingProjectRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Provides real-time live platform counts (actors registered/available, events available,
 * vendors available, investors available, and approved casting studios) for Casting Company
 * registration and subscription pass pages.
 */
@Service
public class CastingLiveStatsService {

    private final UserAccountRepository userAccountRepo;
    private final ArtistProfileRepository artistRepo;
    private final ProfessionalAvailabilityRepository availabilityRepo;
    private final EventRepository eventRepo;
    private final CastingCompanyRepository companyRepo;
    private final CastingProjectRepository projectRepo;

    public CastingLiveStatsService(
            UserAccountRepository userAccountRepo,
            ArtistProfileRepository artistRepo,
            ProfessionalAvailabilityRepository availabilityRepo,
            EventRepository eventRepo,
            CastingCompanyRepository companyRepo,
            CastingProjectRepository projectRepo
    ) {
        this.userAccountRepo = userAccountRepo;
        this.artistRepo = artistRepo;
        this.availabilityRepo = availabilityRepo;
        this.eventRepo = eventRepo;
        this.companyRepo = companyRepo;
        this.projectRepo = projectRepo;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCastingLiveStats() {
        List<UserAccount> users = userAccountRepo.findAll();
        List<ArtistProfile> artists = artistRepo.findAll();
        List<Event> events = eventRepo.findAll();
        List<CastingCompany> companies = companyRepo.findAll();
        List<CastingProject> projects = projectRepo.findAll();
        LocalDate today = LocalDate.now();

        Set<Long> unavailableTodayUserIds = new HashSet<>();
        for (ProfessionalAvailability pa : availabilityRepo.findAll()) {
            if (pa.getUser() != null && today.equals(pa.getAvailableDate())) {
                String st = pa.getStatus() == null ? "" : pa.getStatus().trim().toUpperCase(Locale.ROOT);
                if ("UNAVAILABLE".equals(st) || "BOOKED".equals(st)) {
                    unavailableTodayUserIds.add(pa.getUser().getId());
                }
            }
        }

        Set<String> registeredActorEmails = new LinkedHashSet<>();
        Set<String> availableActorEmails = new LinkedHashSet<>();
        Set<String> suspendedOrRejectedEmails = new HashSet<>();
        long actorsWithoutEmailReg = 0;
        long actorsWithoutEmailAvail = 0;

        long influencersCount = 0;
        long influencersAvailableCount = 0;
        long vendorsRegisteredCount = 0;
        long vendorsAvailableCount = 0;
        long investorsRegisteredCount = 0;
        long investorsAvailableCount = 0;

        for (UserAccount u : users) {
            if (u.getRole() == null) continue;
            String emailKey = normalizeEmail(u.getEmail());
            boolean approvedActive = !u.isSuspended()
                    && (u.getVerificationStatus() == null || u.getVerificationStatus() == VerificationStatus.APPROVED);
            if (u.isSuspended() || u.getVerificationStatus() == VerificationStatus.REJECTED) {
                if (!emailKey.isEmpty()) suspendedOrRejectedEmails.add(emailKey);
            }

            switch (u.getRole()) {
                case ACTOR -> {
                    if (!u.isSuspended()) {
                        if (!emailKey.isEmpty()) registeredActorEmails.add(emailKey);
                        else actorsWithoutEmailReg++;
                        if (approvedActive && !unavailableTodayUserIds.contains(u.getId())) {
                            if (!emailKey.isEmpty()) availableActorEmails.add(emailKey);
                            else actorsWithoutEmailAvail++;
                        }
                    }
                }
                case INFLUENCER -> {
                    if (!u.isSuspended()) {
                        influencersCount++;
                        if (approvedActive && !unavailableTodayUserIds.contains(u.getId())) {
                            influencersAvailableCount++;
                        }
                    }
                }
                case VENDOR -> {
                    if (!u.isSuspended()) {
                        vendorsRegisteredCount++;
                        if (approvedActive) vendorsAvailableCount++;
                    }
                }
                case INVESTOR -> {
                    if (!u.isSuspended()) {
                        investorsRegisteredCount++;
                        if (approvedActive) investorsAvailableCount++;
                    }
                }
                default -> { }
            }
        }

        for (ArtistProfile ap : artists) {
            String emailKey = normalizeEmail(ap.getEmail());
            if (!emailKey.isEmpty() && suspendedOrRejectedEmails.contains(emailKey)) {
                continue;
            }
            if (!emailKey.isEmpty()) {
                registeredActorEmails.add(emailKey);
                availableActorEmails.add(emailKey);
            } else {
                actorsWithoutEmailReg++;
                actorsWithoutEmailAvail++;
            }
        }

        long actorsRegisteredCount = registeredActorEmails.size() + actorsWithoutEmailReg;
        long actorsAvailableCount = availableActorEmails.size() + actorsWithoutEmailAvail;

        long totalEventsCount = events.size();
        long eventsAvailableCount = events.stream()
                .filter(e -> {
                    String st = e.getStatus() == null ? "" : e.getStatus().trim().toUpperCase(Locale.ROOT);
                    return !"CANCELLED".equals(st) && !"COMPLETED".equals(st);
                })
                .count();

        long totalStudiosCount = companies.size();
        long approvedStudiosCount = companies.stream()
                .filter(c -> "Approved".equalsIgnoreCase(c.getAccountStatus())
                        && !"Suspended".equalsIgnoreCase(c.getAccountSuspension()))
                .count();

        long activeProjectsCount = projects.stream()
                .filter(p -> {
                    String st = p.getStatus() == null ? "" : p.getStatus().trim().toUpperCase(Locale.ROOT);
                    return !"CLOSED".equals(st) && !"CANCELLED".equals(st);
                })
                .count();

        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("actorsRegisteredCount", actorsRegisteredCount);
        stats.put("actorsAvailableCount", actorsAvailableCount);
        stats.put("influencersCount", influencersCount);
        stats.put("influencersAvailableCount", influencersAvailableCount);
        stats.put("eventsAvailableCount", eventsAvailableCount);
        stats.put("totalEventsCount", totalEventsCount);
        stats.put("vendorsAvailableCount", vendorsAvailableCount);
        stats.put("vendorsRegisteredCount", vendorsRegisteredCount);
        stats.put("investorsAvailableCount", investorsAvailableCount);
        stats.put("investorsRegisteredCount", investorsRegisteredCount);
        stats.put("approvedStudiosCount", approvedStudiosCount);
        stats.put("totalStudiosCount", totalStudiosCount);
        stats.put("activeProjectsCount", activeProjectsCount);
        stats.put("updatedAt", LocalDateTime.now().toString());
        return stats;
    }

    private static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
