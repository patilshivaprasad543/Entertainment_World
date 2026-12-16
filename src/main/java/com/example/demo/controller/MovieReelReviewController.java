package com.example.demo.controller;

import com.example.demo.model.MediaPromoView;
import com.example.demo.model.MovieReelReview;
import com.example.demo.model.UserAccount;
import com.example.demo.repository.MediaPromoViewRepository;
import com.example.demo.repository.MovieReelReviewRepository;
import com.example.demo.service.SessionAuthService;
import in.sp.main.entity.CastingCompany;
import in.sp.main.repository.CastingCompanyRepository;
import in.sp.main.service.NotificationService;
import in.sp.main.service.SessionAuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@RestController
public class MovieReelReviewController {

    private final MovieReelReviewRepository reviewRepo;
    private final MediaPromoViewRepository mediaPromoViewRepo;
    private final CastingCompanyRepository companyRepo;
    private final SessionAuthService sessionAuthService;
    private final SessionAuthHelper authHelper;
    private final NotificationService notificationService;

    public MovieReelReviewController(
            MovieReelReviewRepository reviewRepo,
            MediaPromoViewRepository mediaPromoViewRepo,
            CastingCompanyRepository companyRepo,
            SessionAuthService sessionAuthService,
            SessionAuthHelper authHelper,
            NotificationService notificationService
    ) {
        this.reviewRepo = reviewRepo;
        this.mediaPromoViewRepo = mediaPromoViewRepo;
        this.companyRepo = companyRepo;
        this.sessionAuthService = sessionAuthService;
        this.authHelper = authHelper;
        this.notificationService = notificationService;
    }

    @GetMapping("/api/movies/{companyId}/{movieId}/reviews")
    public Map<String, Object> listMovieReviews(
            @PathVariable("companyId") Long companyId,
            @PathVariable("movieId") String movieId,
            HttpServletRequest request,
            HttpSession session
    ) {
        requireAnyLoggedInActorOrCompany(request, session);
        List<MovieReelReview> list = reviewRepo.findByCompanyIdAndMovieIdOrderByCreatedAtDescIdDesc(companyId, movieId);
        return buildSummary(list);
    }

    @PostMapping("/api/movies/{companyId}/{movieId}/reviews")
    public ResponseEntity<Map<String, Object>> submitMovieReview(
            @PathVariable("companyId") Long companyId,
            @PathVariable("movieId") String movieId,
            @RequestBody Map<String, Object> body,
            HttpServletRequest request,
            HttpSession session
    ) {
        ReviewerIdentity actor = requireAnyLoggedInActorOrCompany(request, session);
        CastingCompany company = companyRepo.findById(companyId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Studio not found."));

        Integer rating = parseRating(body.get("rating"));
        String comment = body.get("commentText") != null ? String.valueOf(body.get("commentText")).trim() : "";
        String movieTitle = body.get("movieTitle") != null ? String.valueOf(body.get("movieTitle")).trim() : "Studio Movie";

        if (rating == null && comment.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide a star rating (1-5) or a comment.");
        }
        if (rating != null && (rating < 1 || rating > 5)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Rating must be between 1 and 5.");
        }

        MovieReelReview review = new MovieReelReview();
        review.setCompanyId(companyId);
        review.setMovieId(movieId);
        review.setMovieTitle(movieTitle);
        review.setReviewerUserId(actor.userId());
        review.setReviewerName(actor.name());
        review.setReviewerRole(actor.role());
        review.setRating(rating);
        review.setCommentText(comment);
        review.setCreatedAt(LocalDateTime.now());
        MovieReelReview saved = reviewRepo.save(review);

        notificationService.notifyCompany(company.getId(), company.getCompanyEmail(),
                "New Movie Rating & Comment",
                actor.name() + (rating != null ? " rated '" + movieTitle + "' " + rating + "★" : " commented on '" + movieTitle + "'")
                        + (comment.isBlank() ? "" : ": \"" + (comment.length() > 80 ? comment.substring(0, 80) + "..." : comment) + "\""));

        List<MovieReelReview> allForMovie = reviewRepo.findByCompanyIdAndMovieIdOrderByCreatedAtDescIdDesc(companyId, movieId);
        Map<String, Object> resp = buildSummary(allForMovie);
        resp.put("review", toReviewMap(saved));
        return ResponseEntity.status(HttpStatus.CREATED).body(resp);
    }

    @GetMapping("/api/dashboard/movies-reels/reviews")
    public Map<String, Object> listCompanyMovieReviews(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        List<MovieReelReview> all = reviewRepo.findByCompanyIdOrderByCreatedAtDescIdDesc(company.getId());
        Map<String, List<MovieReelReview>> grouped = new LinkedHashMap<>();
        for (MovieReelReview r : all) {
            grouped.computeIfAbsent(r.getMovieId(), k -> new ArrayList<>()).add(r);
        }
        Map<String, Object> byMovie = new LinkedHashMap<>();
        grouped.forEach((mId, list) -> byMovie.put(mId, buildSummary(list)));
        return Map.of("byMovieId", byMovie, "totalReviews", all.size());
    }

    @GetMapping("/api/dashboard/movies-reels/views")
    public Map<String, Object> listCompanyMovieViews(HttpSession session) {
        CastingCompany company = authHelper.requireDashboardCompany(session);
        List<MediaPromoView> rows = mediaPromoViewRepo.findByTargetTypeAndOwnerId("CASTING_VIDEO", company.getId());
        Map<String, List<MediaPromoView>> byItem = new LinkedHashMap<>();
        for (MediaPromoView v : rows) {
            if (v.getItemId() != null) {
                byItem.computeIfAbsent(v.getItemId(), k -> new ArrayList<>()).add(v);
            }
        }
        Map<String, Object> byMovieId = new LinkedHashMap<>();
        byItem.forEach((itemId, list) -> {
            long uniqueViewers = list.stream()
                    .map(MediaPromoView::getViewerUserId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .count();
            byMovieId.put(itemId, Map.of(
                    "views", list.size(),
                    "uniqueViewers", uniqueViewers
            ));
        });
        return Map.of("byMovieId", byMovieId, "totalViews", rows.size());
    }

    public static Map<String, Object> computeRatingStats(List<MovieReelReview> list) {
        // Compute fair average across latest non-null rating per distinct reviewer
        Map<Long, Integer> latestRatingByUser = new LinkedHashMap<>();
        for (MovieReelReview r : list) {
            if (r.getRating() != null && !latestRatingByUser.containsKey(r.getReviewerUserId())) {
                latestRatingByUser.put(r.getReviewerUserId(), r.getRating());
            }
        }
        double avg = latestRatingByUser.isEmpty() ? 0.0
                : Math.round(latestRatingByUser.values().stream().mapToInt(Integer::intValue).average().orElse(0.0) * 10.0) / 10.0;
        long commentCount = list.stream().filter(r -> r.getCommentText() != null && !r.getCommentText().isBlank()).count();
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("avgRating", avg);
        m.put("ratingCount", latestRatingByUser.size());
        m.put("commentCount", commentCount);
        return m;
    }

    private Map<String, Object> buildSummary(List<MovieReelReview> list) {
        Map<String, Object> summary = computeRatingStats(list);
        summary.put("reviews", list.stream().map(this::toReviewMap).toList());
        return summary;
    }

    private Map<String, Object> toReviewMap(MovieReelReview r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", r.getId());
        m.put("companyId", r.getCompanyId());
        m.put("movieId", r.getMovieId());
        m.put("movieTitle", r.getMovieTitle());
        m.put("reviewerName", r.getReviewerName());
        m.put("reviewerRole", r.getReviewerRole());
        m.put("rating", r.getRating());
        m.put("commentText", r.getCommentText());
        m.put("createdAt", r.getCreatedAt() != null ? r.getCreatedAt().toString() : "");
        return m;
    }

    private ReviewerIdentity requireAnyLoggedInActorOrCompany(HttpServletRequest request, HttpSession session) {
        if (session != null && SessionAuthHelper.ROLE_COMPANY.equals(session.getAttribute(SessionAuthHelper.SESSION_ROLE))) {
            CastingCompany c = authHelper.requireCompany(session);
            return new ReviewerIdentity(c.getId(), c.getCompanyName(), "STUDIO");
        }
        UserAccount ua = sessionAuthService.requireUser(request);
        return new ReviewerIdentity(ua.getId(), ua.getFullName(), ua.getRole().name());
    }

    private Integer parseRating(Object raw) {
        if (raw == null || String.valueOf(raw).isBlank()) return null;
        try {
            return Integer.parseInt(String.valueOf(raw).trim());
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private record ReviewerIdentity(Long userId, String name, String role) {}
}
