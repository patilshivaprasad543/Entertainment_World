package com.example.demo.controller;

import com.example.demo.model.BrandCampaign;
import com.example.demo.model.Event;
import com.example.demo.model.PlatformAnnouncement;
import com.example.demo.model.ProfessionalVideo;
import com.example.demo.model.UserAccount;
import com.example.demo.model.UserEventBooking;
import com.example.demo.model.UserRole;
import com.example.demo.repository.BrandCampaignRepository;
import com.example.demo.repository.EventRepository;
import com.example.demo.repository.MovieReelReviewRepository;
import com.example.demo.repository.PlatformAnnouncementRepository;
import com.example.demo.repository.ProfessionalVideoRepository;
import com.example.demo.repository.UserEventBookingRepository;
import com.example.demo.service.SessionAuthService;
import com.example.demo.service.VenueManagementService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.CastingMediaJsonHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

@RestController
@RequestMapping("/api/user/portal")
public class UserPortalController {

    private final SessionAuthService sessionAuthService;
    private final CastingCompanyRepository castingCompanyRepository;
    private final CastingMediaJsonHelper castingMediaJsonHelper;
    private final ProfessionalVideoRepository professionalVideoRepository;
    private final BrandCampaignRepository brandCampaignRepository;
    private final EventRepository eventRepository;
    private final VenueManagementService venueManagementService;
    private final PlatformAnnouncementRepository announcementRepository;
    private final UserEventBookingRepository userEventBookingRepository;
    private final MovieReelReviewRepository movieReelReviewRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.example.demo.repository.ProductionHouseRepository productionHouseRepository;

    public UserPortalController(
            SessionAuthService sessionAuthService,
            CastingCompanyRepository castingCompanyRepository,
            CastingMediaJsonHelper castingMediaJsonHelper,
            ProfessionalVideoRepository professionalVideoRepository,
            BrandCampaignRepository brandCampaignRepository,
            EventRepository eventRepository,
            VenueManagementService venueManagementService,
            PlatformAnnouncementRepository announcementRepository,
            UserEventBookingRepository userEventBookingRepository,
            MovieReelReviewRepository movieReelReviewRepository
    ) {
        this.sessionAuthService = sessionAuthService;
        this.castingCompanyRepository = castingCompanyRepository;
        this.castingMediaJsonHelper = castingMediaJsonHelper;
        this.professionalVideoRepository = professionalVideoRepository;
        this.brandCampaignRepository = brandCampaignRepository;
        this.eventRepository = eventRepository;
        this.venueManagementService = venueManagementService;
        this.announcementRepository = announcementRepository;
        this.userEventBookingRepository = userEventBookingRepository;
        this.movieReelReviewRepository = movieReelReviewRepository;
    }

    @GetMapping("/feed")
    public Map<String, Object> getFeed(HttpServletRequest request) {
        sessionAuthService.requireUser(request, UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER);

        List<Map<String, Object>> movies = new ArrayList<>();
        for (CastingCompany company : castingCompanyRepository.findAll()) {
            if (!"Approved".equalsIgnoreCase(company.getAccountStatus())
                    || "Suspended".equalsIgnoreCase(company.getAccountSuspension())) {
                continue;
            }
            List<Map<String, Object>> items = castingMediaJsonHelper.parseVideos(company.getShowreelVideosJson());
            for (Map<String, Object> item : items) {
                String url = String.valueOf(item.getOrDefault("url", ""));
                if (url.isBlank()) continue;
                String title = String.valueOf(item.getOrDefault("title", "Production Feature"));
                String cat = String.valueOf(item.getOrDefault("category", "Movie"));
                String genreVal = String.valueOf(item.getOrDefault("genre", "")).trim();
                String kind = cat.toLowerCase().contains("trailer") ? "trailer"
                        : (cat.toLowerCase().contains("series") || cat.toLowerCase().contains("short") ? "series" : "movie");
                String itemId = String.valueOf(item.getOrDefault("id", "m-" + movies.size()));
                Map<String, Object> stats = MovieReelReviewController.computeRatingStats(
                        movieReelReviewRepository.findByCompanyIdAndMovieIdOrderByCreatedAtDescIdDesc(company.getId(), itemId));
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("id", "cc-" + company.getId() + "-" + itemId);
                m.put("companyId", company.getId());
                m.put("movieId", itemId);
                m.put("kind", kind);
                m.put("format", cat);
                m.put("title", title);
                m.put("studio", company.getCompanyName() != null ? company.getCompanyName() : "Casting Studio");
                m.put("genre", genreVal.isEmpty() ? cat : genreVal);
                m.put("language", "Hindi / English");
                m.put("duration", "Feature");
                m.put("avgRating", stats.get("avgRating"));
                m.put("ratingCount", stats.get("ratingCount"));
                m.put("commentCount", stats.get("commentCount"));
                m.put("rating", String.valueOf(stats.get("avgRating")));
                m.put("releaseDate", "2026-11-01");
                m.put("releaseLabel", "2026");
                m.put("recentRelease", true);
                m.put("views", 12000);
                m.put("likes", 420);
                m.put("featured", true);
                m.put("trending", true);
                m.put("recommended", true);
                m.put("progress", 0);
                m.put("videoUrl", url);
                m.put("grad", "linear-gradient(135deg,#0f172a,#312e81)");
                m.put("desc", String.valueOf(item.getOrDefault("description", company.getCompanyDescription() != null ? company.getCompanyDescription() : "Uploaded by " + company.getCompanyName())));
                movies.add(m);
            }
        }

        if (productionHouseRepository != null) {
            for (com.example.demo.model.ProductionHouse ph : productionHouseRepository.findAll()) {
                if (ph.isSuspended() || !"APPROVED".equalsIgnoreCase(ph.getVerificationStatus())
                        || ph.getShowreelVideosJson() == null || ph.getShowreelVideosJson().isBlank()) {
                    continue;
                }
                List<Map<String, Object>> phItems = castingMediaJsonHelper.parseVideos(ph.getShowreelVideosJson());
                for (Map<String, Object> item : phItems) {
                    String url = String.valueOf(item.getOrDefault("videoUrl", item.getOrDefault("url", "")));
                    if (url.isBlank()) continue;
                    String title = String.valueOf(item.getOrDefault("title", ph.getCompanyName() + " Release"));
                    String cat = String.valueOf(item.getOrDefault("category", "Trailer"));
                    String kind = cat.toLowerCase().contains("trailer") ? "trailer" : "movie";
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", "ph-" + ph.getId() + "-" + item.getOrDefault("id", movies.size()));
                    m.put("productionHouseId", ph.getId());
                    m.put("kind", kind);
                    m.put("format", cat);
                    m.put("title", title);
                    m.put("studio", ph.getCompanyName());
                    m.put("genre", String.valueOf(item.getOrDefault("genre", cat)));
                    m.put("language", "Hindi / English");
                    m.put("duration", "Feature");
                    m.put("rating", "0.0");
                    m.put("releaseDate", "2026-11-01");
                    m.put("releaseLabel", "2026");
                    m.put("recentRelease", true);
                    m.put("featured", true);
                    m.put("trending", true);
                    m.put("recommended", true);
                    m.put("progress", 0);
                    m.put("videoUrl", url);
                    m.put("grad", "linear-gradient(135deg,#0f172a,#312e81)");
                    m.put("desc", ph.getDescription() != null ? ph.getDescription() : "Official release by " + ph.getCompanyName());
                    movies.add(m);
                }
            }
        }

        for (ProfessionalVideo pv : professionalVideoRepository.findAll(Sort.by(Sort.Direction.DESC, "uploadedAt"))) {
            if (pv.getVideoUrl() == null || pv.getVideoUrl().isBlank()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", "pv-" + pv.getId());
            m.put("kind", "series");
            m.put("title", pv.getTitle() != null ? pv.getTitle() : "Creator Reel");
            m.put("studio", pv.getUser() != null ? pv.getUser().getFullName() : "Verified Creator");
            m.put("genre", pv.getCategory() != null ? pv.getCategory() : "Showreel");
            m.put("language", "Hindi / English");
            m.put("duration", pv.getDurationLabel() != null ? pv.getDurationLabel() : "Reel");
            m.put("rating", "8.5");
            m.put("releaseDate", pv.getUploadedAt() != null ? pv.getUploadedAt().toLocalDate().toString() : "2026-11-01");
            m.put("releaseLabel", "2026");
            m.put("recentRelease", true);
            m.put("views", 5400);
            m.put("likes", 210);
            m.put("featured", false);
            m.put("trending", true);
            m.put("recommended", true);
            m.put("progress", 0);
            m.put("videoUrl", pv.getVideoUrl());
            m.put("grad", "linear-gradient(135deg,#1e3a8a,#0284c7)");
            m.put("desc", "Uploaded by verified talent on Entertainment World.");
            movies.add(m);
        }

        List<Map<String, Object>> promotions = new ArrayList<>();
        for (BrandCampaign c : brandCampaignRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt"))) {
            if ("CANCELLED".equalsIgnoreCase(c.getStatus())) continue;
            String brandName = c.getBrand() != null && c.getBrand().getOrganizationName() != null && !c.getBrand().getOrganizationName().isBlank()
                    ? c.getBrand().getOrganizationName()
                    : (c.getBrand() != null ? c.getBrand().getFullName() : "Partner Brand");
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("id", "bc-" + c.getId());
            p.put("brand", brandName);
            p.put("title", c.getTitle() != null ? c.getTitle() : "Brand Campaign");
            p.put("type", "PUBLISHED".equalsIgnoreCase(c.getStatus()) ? "featured" : "offers");
            p.put("hasVideo", false);
            p.put("offerCode", c.getCampaignCode() != null ? c.getCampaignCode() : "EWBRAND");
            p.put("discount", c.getCampaignType() != null ? c.getCampaignType() : "Brand Collaboration");
            p.put("likes", 120);
            p.put("grad", "linear-gradient(135deg,#059669,#10b981)");
            p.put("desc", c.getDescription() != null ? c.getDescription() : "Active brand promotion on Entertainment World.");
            promotions.add(p);
        }

        List<Map<String, Object>> events = new ArrayList<>();
        for (Event e : eventRepository.findAll(Sort.by(Sort.Direction.ASC, "eventDate"))) {
            if ("CANCELLED".equalsIgnoreCase(e.getStatus())) continue;
            Map<String, Object> ev = new LinkedHashMap<>();
            ev.put("id", "ev-" + e.getId());
            ev.put("dbId", e.getId());
            ev.put("title", e.getEventName() != null ? e.getEventName() : "Live Event");
            ev.put("city", e.getCity() != null ? e.getCity() : "Mumbai");
            ev.put("venue", e.getAddress() != null && !e.getAddress().isBlank() ? e.getAddress() : (e.getArea() != null ? e.getArea() : "Entertainment Arena"));
            ev.put("date", e.getEventDate() != null ? e.getEventDate().toString() : "2026-12-20");
            ev.put("time", e.getStartTime() != null ? e.getStartTime() : "7:00 PM");
            ev.put("price", 999);
            ev.put("upcoming", true);
            ev.put("trending", true);
            ev.put("grad", "linear-gradient(135deg,#1e1b4b,#6366f1)");
            ev.put("desc", e.getDescription() != null ? e.getDescription() : "Live event organized on Entertainment World.");
            ev.put("imageUrl", com.example.demo.service.EventManagementService.resolveCoverUrl(e));
            ev.put("photos", com.example.demo.service.EventManagementService.toPhotoUrls(e));
            ev.put("videos", com.example.demo.service.EventManagementService.toVideoUrls(e));
            ev.put("customerUpdateInfo", com.example.demo.service.EventManagementService.extractCustomerUpdateInfo(e));
            events.add(ev);
        }

        List<Map<String, Object>> venues = venueManagementService.searchPublicVenues(null, null, null, null, null);
        List<PlatformAnnouncement> announcements = announcementRepository.findByActiveTrueOrderByCreatedAtDescIdDesc().stream()
                .filter(a -> AdminGovernanceController.matchesAudienceForRole(a, UserRole.USER))
                .toList();

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("movies", movies);
        payload.put("promotions", promotions);
        payload.put("events", events);
        payload.put("venues", venues);
        payload.put("announcements", announcements);
        return payload;
    }

    @GetMapping("/bookings")
    public List<Map<String, Object>> listMyBookings(HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER);
        List<Map<String, Object>> out = new ArrayList<>();

        for (UserEventBooking b : userEventBookingRepository.findByUserIdOrderByCreatedAtDesc(user.getId())) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("dbId", b.getId());
            m.put("id", b.getBookingCode());
            m.put("type", b.getBookingType());
            m.put("title", b.getTitle());
            m.put("venue", b.getVenue());
            m.put("date", b.getEventDate());
            m.put("quantity", b.getQuantity());
            m.put("amount", b.getAmount());
            m.put("status", b.getStatus());
            m.put("ticketCode", b.getTicketCode());
            m.put("refundNote", b.getRefundNote() != null ? b.getRefundNote() : "");
            m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : "");
            out.add(m);
        }

        for (Map<String, Object> ve : venueManagementService.listRequesterEnquiries(user)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", "VE-" + ve.get("id"));
            m.put("type", "enquiry");
            m.put("title", "Venue Enquiry: " + ve.getOrDefault("venueName", "Venue"));
            m.put("venue", ve.getOrDefault("eventType", "Event"));
            m.put("date", String.valueOf(ve.getOrDefault("eventDate", "")));
            m.put("amount", ve.get("estimatedBudget") != null ? "₹" + ve.get("estimatedBudget") : "Quote Pending");
            m.put("status", String.valueOf(ve.getOrDefault("status", "PENDING")));
            m.put("refundNote", "");
            out.add(m);
        }

        return out;
    }

    @PostMapping("/bookings")
    public ResponseEntity<Map<String, Object>> createBooking(
            @RequestBody Map<String, Object> body,
            HttpServletRequest request
    ) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER);
        String title = String.valueOf(body.getOrDefault("title", "")).trim();
        if (title.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Booking title is required.");
        }
        String bookingType = String.valueOf(body.getOrDefault("type", "event")).trim();
        if (!"enquiry".equalsIgnoreCase(bookingType)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Organizer Event Passes workflow is disabled.");
        }
        String venue = String.valueOf(body.getOrDefault("venue", "")).trim();
        String eventDate = String.valueOf(body.getOrDefault("date", "")).trim();
        String amount = String.valueOf(body.getOrDefault("amount", "₹999")).trim();
        int quantity = 1;
        try {
            if (body.get("quantity") != null) {
                quantity = Math.max(1, Integer.parseInt(String.valueOf(body.get("quantity"))));
            }
        } catch (NumberFormatException ignored) {}

        UserEventBooking booking = new UserEventBooking();
        booking.setUserId(user.getId());
        String prefix = "enquiry".equalsIgnoreCase(bookingType) ? "ENQ" : "BK";
        booking.setBookingCode(prefix + "-2026-" + (1000 + new Random().nextInt(9000)));
        booking.setBookingType(bookingType);
        booking.setTitle(title);
        booking.setVenue(venue);
        booking.setEventDate(eventDate);
        booking.setQuantity(quantity);
        booking.setAmount(amount);
        booking.setStatus("enquiry".equalsIgnoreCase(bookingType) ? "Enquiry Sent" : "Confirmed");
        if (!"enquiry".equalsIgnoreCase(bookingType)) {
            booking.setTicketCode("EW-PASS-" + (10000 + new Random().nextInt(90000)));
        }
        UserEventBooking saved = userEventBookingRepository.save(booking);

        Map<String, Object> resp = new LinkedHashMap<>();
        resp.put("dbId", saved.getId());
        resp.put("id", saved.getBookingCode());
        resp.put("type", saved.getBookingType());
        resp.put("title", saved.getTitle());
        resp.put("venue", saved.getVenue());
        resp.put("date", saved.getEventDate());
        resp.put("quantity", saved.getQuantity());
        resp.put("amount", saved.getAmount());
        resp.put("status", saved.getStatus());
        resp.put("ticketCode", saved.getTicketCode());
        resp.put("refundNote", "");
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @PostMapping("/bookings/{dbId}/cancel")
    public Map<String, Object> cancelBooking(@PathVariable("dbId") Long dbId, HttpServletRequest request) {
        UserAccount user = sessionAuthService.requireUser(request, UserRole.USER, UserRole.ACTOR, UserRole.INFLUENCER);
        UserEventBooking booking = userEventBookingRepository.findById(dbId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Booking not found."));
        if (!booking.getUserId().equals(user.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Access denied.");
        }
        booking.setStatus("Cancelled");
        booking.setRefundNote("Refund initiated (3-5 business days)");
        UserEventBooking saved = userEventBookingRepository.save(booking);
        return Map.of(
                "dbId", saved.getId(),
                "id", saved.getBookingCode(),
                "status", saved.getStatus(),
                "refundNote", saved.getRefundNote()
        );
    }
}
